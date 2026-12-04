package com.example.leave_management.dto;

import java.time.LocalDate;

public record HolidayResponse(Long id, String name, LocalDate date, String choice, boolean submitted) {
}