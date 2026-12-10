package com.example.leave_management.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

public record RemarksRequest(@NotNull List<Long> optionIds) {
}