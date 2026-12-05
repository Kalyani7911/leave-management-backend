package com.example.leave_management.dto;

public record ReasonResponse(Long id, String kind, String category, String label, boolean archived) {
}