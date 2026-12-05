package com.example.leave_management.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.ImportResult;
import com.example.leave_management.entity.GovernmentHoliday;
import com.example.leave_management.repository.GovernmentHolidayRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class HolidayImportService {

    private static final int MAX_ROWS = 100;
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy-M-d"),
            DateTimeFormatter.ofPattern("d-M-yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"));

    private final GovernmentHolidayRepository holidayRepo;

    // columns: holiday_name, date
    public ImportResult importHolidays(List<String[]> rows) {
        if (rows.size() > MAX_ROWS + 1) {
            return failure("The file has more than " + MAX_ROWS + " rows. Please split it into smaller files.");
        }

        List<ImportResult.RowError> errors = new ArrayList<>();
        List<GovernmentHoliday> toSave = new ArrayList<>();
        Set<LocalDate> datesInFile = new HashSet<>();

        for (int i = 0; i < rows.size(); i++) {
            String[] cells = rows.get(i);
            if (isEmptyRow(cells) || (i == 0 && isHeader(cells[0]))) {
                continue;
            }
            try {
                if (cells.length < 2) {
                    throw new IllegalArgumentException("Expected 2 columns: holiday_name, date");
                }
                String name = cells[0].trim();
                if (name.isEmpty()) {
                    throw new IllegalArgumentException("holiday_name is required");
                }
                if (name.length() > 100) {
                    throw new IllegalArgumentException("holiday_name is longer than 100 characters");
                }
                LocalDate date = parseDate(cells[1]);
                if (!datesInFile.add(date)) {
                    throw new IllegalArgumentException("The date " + date + " appears more than once in this file");
                }
                if (holidayRepo.existsByHolidayDate(date)) {
                    throw new IllegalArgumentException("A holiday already exists on " + date);
                }
                GovernmentHoliday holiday = new GovernmentHoliday();
                holiday.setName(name);
                holiday.setHolidayDate(date);
                toSave.add(holiday);
            } catch (IllegalArgumentException ex) {
                errors.add(new ImportResult.RowError(i + 1, ex.getMessage()));
            }
        }

        if (!errors.isEmpty()) {
            return new ImportResult(0, errors); // all or nothing
        }
        if (toSave.isEmpty()) {
            return failure("The file has no holidays.");
        }
        holidayRepo.saveAll(toSave);
        return new ImportResult(toSave.size(), List.of());
    }

    private static LocalDate parseDate(String text) {
        String value = text.trim();
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        throw new IllegalArgumentException(
                "Invalid date '" + value + "'. Use the format yyyy-MM-dd, for example 2028-01-26");
    }

    private static boolean isHeader(String first) {
        String value = first.trim();
        return value.equalsIgnoreCase("holiday_name") || value.equalsIgnoreCase("holiday name")
                || value.equalsIgnoreCase("name");
    }

    private static boolean isEmptyRow(String[] cells) {
        for (String cell : cells) {
            if (cell != null && !cell.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static ImportResult failure(String message) {
        return new ImportResult(0, List.of(new ImportResult.RowError(0, message)));
    }
}