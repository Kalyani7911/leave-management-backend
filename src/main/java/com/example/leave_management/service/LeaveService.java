package com.example.leave_management.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.BalanceResponse;
import com.example.leave_management.dto.CurrentUser;
import com.example.leave_management.dto.LeaveRequestDto;
import com.example.leave_management.dto.LeaveResponse;
import com.example.leave_management.entity.Employee;
import com.example.leave_management.entity.LeaveRequest;
import com.example.leave_management.entity.LeaveStatus;
import com.example.leave_management.entity.LeaveType;
import com.example.leave_management.entity.Role;
import com.example.leave_management.exception.BusinessRuleException;
import com.example.leave_management.exception.ForbiddenException;
import com.example.leave_management.exception.InsufficientLeaveBalanceException;
import com.example.leave_management.exception.ResourceNotFoundException;
import com.example.leave_management.repository.EmployeeRepository;
import com.example.leave_management.repository.LeaveRequestRepository;
import com.example.leave_management.repository.LeaveTypeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LeaveService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final String HOLIDAY_TYPE = "Government Holiday";
    private static final String MEDICAL_TYPE = "Medical Reason";
    private static final long LONG_LEAVE_DAYS = 5;

    private final LeaveRequestRepository leaveRepo;
    private final EmployeeRepository employeeRepo;
    private final LeaveTypeRepository typeRepo;

    @Transactional
    public LeaveResponse apply(LeaveRequestDto dto, CurrentUser user) {
        if (!dto.employeeId().equals(user.id())) {
            throw new ForbiddenException("You can only request leave for yourself");
        }
        if (dto.toDate().isBefore(dto.fromDate())) {
            throw new BusinessRuleException("To date cannot be before from date");
        }

        Employee employee = employeeRepo.findById(dto.employeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveType type = typeRepo.findById(dto.leaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));

        LocalDate today = LocalDate.now(ZONE);
        boolean holiday = HOLIDAY_TYPE.equalsIgnoreCase(type.getName());
        if (!holiday && dto.fromDate().isAfter(today.plusMonths(1))) {
            throw new BusinessRuleException("Leave can only be requested up to one month in advance");
        }
        if (MEDICAL_TYPE.equalsIgnoreCase(type.getName()) && dto.fromDate().getYear() < today.getYear()) {
            throw new BusinessRuleException("Medical Reason leave cannot be requested for a previous year");
        }

        boolean overlaps = leaveRepo.existsOverlap(employee.getId(), dto.fromDate(), dto.toDate(),
                List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED));
        if (overlaps) {
            throw new BusinessRuleException("You already have leave on these dates");
        }
        long days = ChronoUnit.DAYS.between(dto.fromDate(), dto.toDate()) + 1;
        // a leave type without a quota (Loss of Pay) has no yearly limit
        if (type.getYearlyQuota() != null) {

            long used = leaveRepo.usedDays(employee.getId(), type.getId(), dto.fromDate().getYear());
            if (used + days > type.getYearlyQuota()) {
                throw new InsufficientLeaveBalanceException("Only " + (type.getYearlyQuota() - used)
                        + " day(s) of " + type.getName() + " left");
            }
        }

        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setLeaveType(type);
        request.setFromDate(dto.fromDate());
        request.setToDate(dto.toDate());
        request.setReason(dto.reason().trim());
        request.setHrOnly(days > LONG_LEAVE_DAYS);
        return toResponse(leaveRepo.save(request));
    }

    public List<LeaveResponse> forEmployee(Long employeeId, Integer year, CurrentUser user) {
        requireCanView(employeeId, user);
        List<LeaveRequest> requests = (year == null)
                ? leaveRepo.findByEmployeeIdOrderByFromDateDesc(employeeId)
                : leaveRepo.findByEmployeeAndYear(employeeId, year);
        return requests.stream().map(this::toResponse).toList();
    }

    // HR sees everyone, a manager sees only the people who report to them
    public List<LeaveResponse> search(Integer year, String q, CurrentUser user) {
        if (user.role() == Role.EMPLOYEE) {
            throw new ForbiddenException("Only managers and HR can view team records");
        }
        int y = (year == null) ? LocalDate.now(ZONE).getYear() : year;
        String text = (q == null) ? "" : q.trim();
        List<LeaveRequest> found = user.isHr()
                ? leaveRepo.searchAll(y, text)
                : leaveRepo.searchTeam(y, user.id(), text);
        return found.stream().map(this::toResponse).toList();
    }

    public List<LeaveResponse> pendingForManager(Long managerId, CurrentUser user) {
        if (!managerId.equals(user.id()) && !user.isHr()) {
            throw new ForbiddenException("You can only see requests from your own team");
        }
        return leaveRepo.findByEmployeeManagerIdAndStatusAndHrOnlyFalse(managerId, LeaveStatus.PENDING).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public LeaveResponse decide(Long id, LeaveStatus newStatus, String reason, CurrentUser user) {
        LeaveRequest request = leaveRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found"));

        Employee owner = request.getEmployee();
        if (owner.getId().equals(user.id())) {
            throw new ForbiddenException("You cannot approve or reject your own request");
        }
        if (request.isHrOnly() && !user.isHr()) {
            throw new ForbiddenException("This long leave can only be decided by HR");
        }
        if (!isManagerOf(owner, user) && !user.isHr()) {
            throw new ForbiddenException("You can only decide requests from your own team");
        }
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new BusinessRuleException("Only pending requests can be approved or rejected");
        }

        request.setStatus(newStatus);
        request.setDecisionReason(reason.trim());
        return toResponse(request);
    }

    public List<BalanceResponse> balance(Long employeeId, CurrentUser user) {
        requireCanView(employeeId, user);
        int year = LocalDate.now(ZONE).getYear();
        return typeRepo.findAll().stream()
                .map(type -> {
                    long used = leaveRepo.usedDays(employeeId, type.getId(), year);
                    Integer quota = type.getYearlyQuota();
                    Long remaining = (quota == null) ? null : (long) quota - used;
                    return new BalanceResponse(type.getName(), quota, used, remaining);
                })
                .toList();
    }

    // you can view your own data, your team's data (if you are their manager), or
    // anyone's (HR)
    private void requireCanView(Long employeeId, CurrentUser user) {
        if (employeeId.equals(user.id()) || user.isHr()) {
            return;
        }
        Employee target = employeeRepo.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        if (!isManagerOf(target, user)) {
            throw new ForbiddenException("You are not allowed to view this employee's leave");
        }
    }

    private boolean isManagerOf(Employee employee, CurrentUser user) {
        return employee.getManager() != null && employee.getManager().getId().equals(user.id());
    }

    private LeaveResponse toResponse(LeaveRequest l) {
        long days = ChronoUnit.DAYS.between(l.getFromDate(), l.getToDate()) + 1;
        return new LeaveResponse(l.getId(), l.getEmployee().getEmployeeCode(), l.getEmployee().getName(),
                l.getLeaveType().getName(), l.getFromDate(), l.getToDate(), days, l.getReason(),
                l.getStatus(), l.getDecisionReason());
    }
}