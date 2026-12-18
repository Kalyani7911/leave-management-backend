package com.example.leave_management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
                @NotBlank String employeeCode,
                @NotBlank String email,
                @NotBlank @Size(min = 8, max = 100) String newPassword) {
}