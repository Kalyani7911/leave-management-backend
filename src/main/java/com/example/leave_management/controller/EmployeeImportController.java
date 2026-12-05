package com.example.leave_management.controller;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.leave_management.dto.CurrentUser;
import com.example.leave_management.dto.EmployeeImportResult;
import com.example.leave_management.exception.BusinessRuleException;
import com.example.leave_management.service.EmployeeImportService;
import com.example.leave_management.service.TableReader;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/employees/import")
@RequiredArgsConstructor
public class EmployeeImportController {

    private final EmployeeImportService service;

    @PostMapping("/onboard")
    public EmployeeImportResult onboard(@RequestParam("file") MultipartFile file) {
        return service.onboard(readRows(file, 6));
    }

    @PostMapping("/offboard")
    public EmployeeImportResult offboard(@RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) {
        return service.offboard(readRows(file, 2), CurrentUser.from(jwt));
    }

    private List<String[]> readRows(MultipartFile file, int columns) {
        if (file.isEmpty()) {
            throw new BusinessRuleException("Please choose a file to upload");
        }
        try (InputStream in = file.getInputStream()) {
            return TableReader.read(file.getOriginalFilename(), in, columns);
        } catch (IOException ex) {
            throw new BusinessRuleException(
                    "The file could not be read. Please check that it is a valid .csv or .xlsx file");
        }
    }
}