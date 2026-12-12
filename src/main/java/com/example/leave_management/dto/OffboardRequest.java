package com.example.leave_management.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record OffboardRequest(
        @NotNull LocalDate lastWorkingDate,
        @NotBlank String reason) {
}