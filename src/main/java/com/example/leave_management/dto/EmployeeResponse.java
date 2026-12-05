package com.example.leave_management.dto;

import com.example.leave_management.entity.Role;

public record EmployeeResponse(
                Long id,
                String employeeCode,
                String name,
                String email,
                Role role,
                String department,
                String manager) {
}