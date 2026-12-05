package com.example.leave_management.dto;

import java.util.List;

public record EmployeeImportResult(int imported, List<Created> created, List<ImportResult.RowError> errors) {

    public record Created(String employeeCode, String name) {
    }
}