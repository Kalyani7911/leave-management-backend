package com.example.leave_management.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.leave_management.dto.CreateHrRequest;
import com.example.leave_management.dto.EmployeeResponse;
import com.example.leave_management.service.AdminService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService service;

    @GetMapping("/hr-users")
    public List<EmployeeResponse> hrUsers() {
        return service.hrUsers();
    }

    @PostMapping("/hr-users")
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeResponse createHr(@Valid @RequestBody CreateHrRequest request) {
        return service.createHr(request);
    }
}