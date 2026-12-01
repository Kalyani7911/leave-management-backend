package com.example.leave_management.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.ImportResult;
import com.example.leave_management.entity.Employee;
import com.example.leave_management.entity.LeaveRequest;
import com.example.leave_management.entity.LeaveStatus;
import com.example.leave_management.entity.LeaveType;
import com.example.leave_management.repository.EmployeeRepository;
import com.example.leave_management.repository.LeaveRequestRepository;
import com.example.leave_management.repository.LeaveTypeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class LeaveImportService {

    private static final int MAX_ROWS = 2000;
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy-M-d"),
            DateTimeFormatter.ofPattern("d-M-yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"));

    private final EmployeeRepository employeeRepo;
    private final LeaveTypeRepository typeRepo;
    private final LeaveRequestRepository leaveRepo;

    public ImportResult importCsv(InputStream in) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        if (!lines.isEmpty() && lines.get(0).startsWith("\uFEFF")) {
            lines.set(0, lines.get(0).substring(1));
        }

        // some Excel installations save CSV files with semicolons
        char delimiter = (!lines.isEmpty() && lines.get(0).contains(";") && !lines.get(0).contains(","))
                ? ';'
                : ',';

        List<String[]> rows = new ArrayList<>();
        for (String line : lines) {
            rows.add(splitLine(line, delimiter));
        }
        return importRows(rows);
    }

    // rows.get(0) is line 1 of the file. Used by both the CSV and the Excel
    // readers.
    public ImportResult importRows(List<String[]> rows) {
        if (rows.size() > MAX_ROWS + 1) {
            return new ImportResult(0, List.of(new ImportResult.RowError(0,
                    "The file has more than " + MAX_ROWS + " rows. Please split it into smaller files.")));
        }

        List<ImportResult.RowError> errors = new ArrayList<>();
        List<LeaveRequest> toSave = new ArrayList<>();
        Map<Long, List<LocalDate[]>> seen = new HashMap<>();

        for (int i = 0; i < rows.size(); i++) {
            String[] cells = rows.get(i);
            if (isEmptyRow(cells) || (i == 0 && isHeader(cells))) {
                continue;
            }
            try {
                toSave.add(buildRequest(cells, seen));
            } catch (IllegalArgumentException ex) {
                errors.add(new ImportResult.RowError(i + 1, ex.getMessage()));
            }
        }

        if (!errors.isEmpty()) {
            return new ImportResult(0, errors); // all or nothing
        }
        if (toSave.isEmpty()) {
            return new ImportResult(0, List.of(new ImportResult.RowError(0, "The file has no leave records.")));
        }
        leaveRepo.saveAll(toSave);
        return new ImportResult(toSave.size(), List.of());
    }

    public ImportResult importXlsx(InputStream in) throws IOException {
        List<String[]> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (Workbook workbook = openWorkbook(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 0; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                String[] cells = new String[5];
                for (int c = 0; c < 5; c++) {
                    Cell cell = (row == null) ? null : row.getCell(c);
                    if (cell == null) {
                        cells[c] = "";
                    } else if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                        cells[c] = cell.getLocalDateTimeCellValue().toLocalDate().toString();
                    } else {
                        cells[c] = formatter.formatCellValue(cell).trim();
                    }
                }
                rows.add(cells);
            }
        }
        return importRows(rows);
    }

    private Workbook openWorkbook(InputStream in) throws IOException {
        try {
            return new XSSFWorkbook(in);
        } catch (RuntimeException ex) {
            throw new IOException("Not a valid .xlsx file", ex);
        }
    }

    private LeaveRequest buildRequest(String[] cells, Map<Long, List<LocalDate[]>> seen) {
        if (cells.length < 5) {
            throw new IllegalArgumentException(
                    "Expected 5 columns: employee_id, leave_type, from_date, to_date, reason");
        }
        String code = cells[0].trim().toUpperCase();
        String typeName = cells[1].trim();
        String reason = cells[4].trim();

        Employee employee = employeeRepo.findByEmployeeCode(code)
                .orElseThrow(() -> new IllegalArgumentException("Unknown employee ID '" + cells[0].trim() + "'"));
        LeaveType type = typeRepo.findByNameIgnoreCase(typeName)
                .orElseThrow(() -> new IllegalArgumentException("Unknown leave type '" + typeName + "'"));

        LocalDate from = parseDate(cells[2], "from_date");
        LocalDate to = parseDate(cells[3], "to_date");
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("to_date is before from_date");
        }
        if (reason.isEmpty()) {
            throw new IllegalArgumentException("reason is required");
        }
        if (reason.length() > 500) {
            throw new IllegalArgumentException("reason is longer than 500 characters");
        }

        List<LocalDate[]> ranges = seen.computeIfAbsent(employee.getId(), k -> new ArrayList<>());
        for (LocalDate[] range : ranges) {
            if (!from.isAfter(range[1]) && !to.isBefore(range[0])) {
                throw new IllegalArgumentException("These dates overlap another row for " + code + " in this file");
            }
        }
        if (leaveRepo.existsOverlap(employee.getId(), from, to,
                List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED))) {
            throw new IllegalArgumentException("These dates overlap leave that already exists for " + code);
        }
        ranges.add(new LocalDate[] { from, to });

        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setLeaveType(type);
        request.setFromDate(from);
        request.setToDate(to);
        request.setReason(reason);
        request.setStatus(LeaveStatus.APPROVED); // imported records are history
        return request;
    }

    private static LocalDate parseDate(String text, String column) {
        String value = text.trim();
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        throw new IllegalArgumentException(
                "Invalid " + column + " '" + value + "'. Use the format yyyy-MM-dd, for example 2025-03-10");
    }

    private static boolean isEmptyRow(String[] cells) {
        for (String cell : cells) {
            if (cell != null && !cell.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static boolean isHeader(String[] cells) {
        String first = cells[0].trim();
        return first.equalsIgnoreCase("employee_id") || first.equalsIgnoreCase("employee id");
    }

    // splits one CSV line, keeping commas that are inside "quotes"
    private static String[] splitLine(String line, char delimiter) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == delimiter && !inQuotes) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts.toArray(new String[0]);
    }
}