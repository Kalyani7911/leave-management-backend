package com.example.leave_management.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.example.leave_management.exception.BusinessRuleException;

/**
 * Reads a .csv or .xlsx file into rows of text cells (row 0 is line 1 of the
 * file).
 */
public final class TableReader {

    private TableReader() {
    }

    public static List<String[]> read(String fileName, InputStream in, int columns) throws IOException {
        String name = fileName == null ? "" : fileName.toLowerCase();
        if (name.endsWith(".csv")) {
            return readCsv(in);
        }
        if (name.endsWith(".xlsx")) {
            return readXlsx(in, columns);
        }
        throw new BusinessRuleException("Please upload a .csv or .xlsx file");
    }

    private static List<String[]> readCsv(InputStream in) throws IOException {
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
        char delimiter = (!lines.isEmpty() && lines.get(0).contains(";") && !lines.get(0).contains(","))
                ? ';'
                : ',';
        List<String[]> rows = new ArrayList<>();
        for (String line : lines) {
            rows.add(splitLine(line, delimiter));
        }
        return rows;
    }

    private static List<String[]> readXlsx(InputStream in, int columns) throws IOException {
        List<String[]> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        Workbook workbook;
        try {
            workbook = new XSSFWorkbook(in);
        } catch (RuntimeException ex) {
            throw new IOException("Not a valid .xlsx file", ex);
        }
        try (workbook) {
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 0; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                String[] cells = new String[columns];
                for (int c = 0; c < columns; c++) {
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
        return rows;
    }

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