package com.example.leave_management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DecisionDto(@NotBlank @Size(max = 300) String reason) {
}