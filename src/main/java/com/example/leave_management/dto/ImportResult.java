package com.example.leave_management.dto;

import java.util.List;

public record ImportResult(int imported, List<RowError> errors) {

    public record RowError(int row, String message) {
    }
}