package com.example.leave_management.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.CurrentUser;
import com.example.leave_management.dto.HolidayResponse;
import com.example.leave_management.entity.Employee;
import com.example.leave_management.entity.GovernmentHoliday;
import com.example.leave_management.entity.HolidayChoice;
import com.example.leave_management.entity.LeaveRequest;
import com.example.leave_management.entity.LeaveStatus;
import com.example.leave_management.entity.LeaveType;
import com.example.leave_management.exception.BusinessRuleException;
import com.example.leave_management.exception.InsufficientLeaveBalanceException;
import com.example.leave_management.exception.ResourceNotFoundException;
import com.example.leave_management.repository.EmployeeRepository;
import com.example.leave_management.repository.GovernmentHolidayRepository;
import com.example.leave_management.repository.HolidayChoiceRepository;
import com.example.leave_management.repository.LeaveRequestRepository;
import com.example.leave_management.repository.LeaveTypeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HolidayService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final String HOLIDAY_TYPE = "Government Holiday";

    private final GovernmentHolidayRepository holidayRepo;
    private final HolidayChoiceRepository choiceRepo;
    private final LeaveRequestRepository leaveRepo;
    private final LeaveTypeRepository typeRepo;
    private final EmployeeRepository employeeRepo;

    public List<HolidayResponse> list(Integer year, CurrentUser user) {
        int y = (year == null) ? LocalDate.now(ZONE).getYear() : year;
        Map<Long, HolidayChoice> choices = choiceRepo.findByEmployeeId(user.id()).stream()
                .collect(Collectors.toMap(HolidayChoice::getHolidayId, Function.identity()));
        return holidayRepo
                .findByHolidayDateBetweenOrderByHolidayDate(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31))
                .stream()
                .map(h -> toResponse(h, choices.get(h.getId())))
                .toList();
    }

    @Transactional
    public HolidayResponse choose(Long holidayId, boolean avail, CurrentUser user) {
        GovernmentHoliday holiday = holidayRepo.findById(holidayId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday not found"));

        HolidayChoice choice = choiceRepo.findByEmployeeIdAndHolidayId(user.id(), holidayId)
                .orElseGet(() -> {
                    HolidayChoice created = new HolidayChoice();
                    created.setEmployeeId(user.id());
                    created.setHolidayId(holidayId);
                    return created;
                });

        if (avail) {
            boolean alreadyAvailed = choice.isAvailed() && choice.getLeaveRequestId() != null;
            if (!alreadyAvailed) {
                Employee employee = employeeRepo.findById(user.id())
                        .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
                LeaveType type = typeRepo.findByNameIgnoreCase(HOLIDAY_TYPE)
                        .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
                LocalDate date = holiday.getHolidayDate();

                if (leaveRepo.existsOverlap(employee.getId(), date, date,
                        List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED))) {
                    throw new BusinessRuleException("You already have leave on " + date);
                }
                long used = leaveRepo.usedDays(employee.getId(), type.getId(), date.getYear());
                if (type.getYearlyQuota() != null && used + 1 > type.getYearlyQuota()) {
                    throw new InsufficientLeaveBalanceException(
                            "All " + type.getYearlyQuota() + " government holiday days are already used");
                }

                LeaveRequest leave = new LeaveRequest();
                leave.setEmployee(employee);
                leave.setLeaveType(type);
                leave.setFromDate(date);
                leave.setToDate(date);
                leave.setReason(holiday.getName());
                leave.setStatus(LeaveStatus.APPROVED);
                choice.setLeaveRequestId(leaveRepo.save(leave).getId());
            }
            choice.setAvailed(true);
        } else {
            if (choice.getLeaveRequestId() != null) {
                Long leaveId = choice.getLeaveRequestId();
                choice.setLeaveRequestId(null);
                leaveRepo.deleteById(leaveId);
            }
            choice.setAvailed(false);
        }

        return toResponse(holiday, choiceRepo.save(choice));
    }

    private HolidayResponse toResponse(GovernmentHoliday h, HolidayChoice c) {
        String choice = (c == null) ? null : (c.isAvailed() ? "AVAIL" : "NOT_AVAIL");
        return new HolidayResponse(h.getId(), h.getName(), h.getHolidayDate(), choice);
    }
}