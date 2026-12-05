package com.example.leave_management.controller;

import java.io.IOException;
import java.io.InputStream;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.leave_management.dto.ImportResult;
import com.example.leave_management.exception.BusinessRuleException;
import com.example.leave_management.service.HolidayImportService;
import com.example.leave_management.service.TableReader;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/holidays/import")
@RequiredArgsConstructor
public class HolidayImportController {

    private final HolidayImportService service;

    @PostMapping
    public ImportResult importHolidays(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessRuleException("Please choose a file to upload");
        }
        try (InputStream in = file.getInputStream()) {
            return service.importHolidays(TableReader.read(file.getOriginalFilename(), in, 2));
        } catch (IOException ex) {
            throw new BusinessRuleException(
                    "The file could not be read. Please check that it is a valid .csv or .xlsx file");
        }
    }
}