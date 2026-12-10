package com.example.leave_management.dto;

import java.time.LocalDate;
import java.util.List;

import com.example.leave_management.entity.Role;

public record EmployeeResponse(
        Long id,
        String employeeCode,
        String name,
        String email,
        Role role,
        String department,
        String manager,
        String employeeType,
        LocalDate joiningDate,
        LocalDate lastWorkingDate,
        boolean active,
        String offboardReason,
        boolean remarksSubmitted,
        List<Remark> remarks) {

    public record Remark(Long id, String label) {
    }
}