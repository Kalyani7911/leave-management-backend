package com.example.leave_management.service;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.CurrentUser;
import com.example.leave_management.dto.EmployeeResponse;
import com.example.leave_management.dto.OffboardRequest;
import com.example.leave_management.entity.Employee;
import com.example.leave_management.entity.LeaveRequest;
import com.example.leave_management.entity.LeaveStatus;
import com.example.leave_management.entity.ReasonOption;
import com.example.leave_management.entity.Role;
import com.example.leave_management.exception.BusinessRuleException;
import com.example.leave_management.exception.ForbiddenException;
import com.example.leave_management.exception.ResourceNotFoundException;
import com.example.leave_management.repository.EmployeeRepository;
import com.example.leave_management.repository.LeaveRequestRepository;
import com.example.leave_management.repository.ReasonOptionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmployeeService {

    private final EmployeeRepository employeeRepo;
    private final ReasonOptionRepository reasonRepo;
    private final LeaveRequestRepository leaveRepo;

    // status: active (default), offboarded or all
    public List<EmployeeResponse> list(String status) {
        List<Employee> found = switch (status.toLowerCase()) {
            case "offboarded" -> employeeRepo.findByActiveFalse();
            case "all" -> employeeRepo.findAll();
            default -> employeeRepo.findByActiveTrue();
        };
        return found.stream()
                .sorted(Comparator.comparing(Employee::getEmployeeCode))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public EmployeeResponse setRemarks(Long id, List<Long> optionIds) {
        Employee employee = employeeRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        if (employee.isRemarksSubmitted()) {
            throw new BusinessRuleException("Remarks are already submitted and cannot be changed");
        }

        Set<ReasonOption> chosen = new HashSet<>();
        for (Long optionId : optionIds) {
            ReasonOption option = reasonRepo.findById(optionId)
                    .orElseThrow(() -> new ResourceNotFoundException("Remark not found"));
            if (!"REMARK".equals(option.getKind())) {
                throw new BusinessRuleException("That item is not a remark");
            }
            if (option.isArchived() && !employee.getRemarks().contains(option)) {
                throw new BusinessRuleException("The remark '" + option.getLabel() + "' is archived");
            }
            chosen.add(option);
        }

        employee.getRemarks().clear();
        employee.getRemarks().addAll(chosen);
        employee.setRemarksSubmitted(true);
        return toResponse(employee);
    }

    @Transactional
    public EmployeeResponse offboard(Long id, OffboardRequest request, CurrentUser user) {
        Employee employee = employeeRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        if (!employee.isActive()) {
            throw new BusinessRuleException(employee.getEmployeeCode() + " is already offboarded");
        }
        if (employee.getId().equals(user.id())) {
            throw new BusinessRuleException("You cannot offboard yourself");
        }
        if (employee.getRole() == Role.ADMIN) {
            throw new ForbiddenException("The Admin cannot be offboarded");
        }
        if (employee.getRole() == Role.HR && user.role() != Role.ADMIN) {
            throw new ForbiddenException("Only the Admin can offboard an HR user");
        }
        if (request.lastWorkingDate().isBefore(employee.getJoiningDate())) {
            throw new BusinessRuleException("The last working day cannot be before the onboarding date");
        }

        List<String> team = employeeRepo.findByManagerIdAndActiveTrue(id).stream()
                .map(Employee::getName)
                .toList();
        if (!team.isEmpty()) {
            throw new BusinessRuleException(employee.getName() + " still has active team members ("
                    + String.join(", ", team) + "). Reassign them first.");
        }

        ReasonOption reason = reasonRepo
                .findFirstByKindAndLabelIgnoreCaseAndArchivedFalse("OFFBOARD", request.reason().trim())
                .orElseThrow(() -> new BusinessRuleException("Unknown offboarding reason"));

        employee.setActive(false);
        employee.setLastWorkingDate(request.lastWorkingDate());
        employee.setOffboardReason(reason.getLabel());

        // requests that were still waiting cannot be decided any more
        for (LeaveRequest leave : leaveRepo.findByEmployeeIdAndStatus(id, LeaveStatus.PENDING)) {
            leave.setStatus(LeaveStatus.CANCELLED);
            leave.setDecisionReason("Cancelled: employee offboarded");
        }
        return toResponse(employee);
    }

    public EmployeeResponse toResponse(Employee e) {
        List<EmployeeResponse.Remark> remarks = e.getRemarks().stream()
                .sorted(Comparator.comparing(ReasonOption::getLabel))
                .map(r -> new EmployeeResponse.Remark(r.getId(), r.getLabel()))
                .toList();
        return new EmployeeResponse(
                e.getId(), e.getEmployeeCode(), e.getName(), e.getEmail(), e.getRole(),
                e.getDepartment().getName(),
                e.getManager() == null ? null : e.getManager().getName(),
                e.getEmployeeType().name(), e.getJoiningDate(), e.getLastWorkingDate(),
                e.isActive(), e.getOffboardReason(), e.isRemarksSubmitted(), remarks);
    }
}