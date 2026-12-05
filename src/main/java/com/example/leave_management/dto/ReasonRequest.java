package com.example.leave_management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReasonRequest(
        @NotBlank String kind,
        String category,
        @NotBlank @Size(max = 100) String label) {
}