package com.example.leave_management.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.leave_management.dto.CurrentUser;
import com.example.leave_management.dto.EmployeeResponse;
import com.example.leave_management.dto.OffboardRequest;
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

    @PostMapping("/{id}/offboard")
    public EmployeeResponse offboard(@PathVariable Long id,
            @Valid @RequestBody OffboardRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.offboard(id, request, CurrentUser.from(jwt));
    }
}