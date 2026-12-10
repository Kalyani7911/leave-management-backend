package com.example.leave_management.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.leave_management.dto.EmployeeResponse;
import com.example.leave_management.dto.RemarksRequest;
import com.example.leave_management.service.EmployeeService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService service;

    @PutMapping("/{id}/remarks")
    public EmployeeResponse setRemarks(@PathVariable Long id, @Valid @RequestBody RemarksRequest request) {
        return service.setRemarks(id, request.optionIds());
    }
}