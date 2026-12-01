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
import com.example.leave_management.service.LeaveImportService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/leaves")
@RequiredArgsConstructor
public class LeaveImportController {

    private final LeaveImportService importService;

    @PostMapping("/import")
    public ImportResult importLeaves(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessRuleException("Please choose a file to upload");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();

        try (InputStream in = file.getInputStream()) {
            if (name.endsWith(".csv")) {
                return importService.importCsv(in);
            }
            if (name.endsWith(".xlsx")) {
                return importService.importXlsx(in);
            }
        } catch (IOException ex) {
            throw new BusinessRuleException(
                    "The file could not be read. Please check that it is a valid .csv or .xlsx file");
        }
        throw new BusinessRuleException("Please upload a .csv or .xlsx file");
    }
}