package com.example.leave_management.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.leave_management.dto.ReasonRequest;
import com.example.leave_management.dto.ReasonResponse;
import com.example.leave_management.service.ReasonService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/reasons")
@RequiredArgsConstructor
public class ReasonController {

    private final ReasonService service;

    @GetMapping
    public List<ReasonResponse> active() {
        return service.active();
    }

    @GetMapping("/all")
    public List<ReasonResponse> all() {
        return service.all();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReasonResponse add(@Valid @RequestBody ReasonRequest request) {
        return service.add(request);
    }

    @PutMapping("/{id}/archive")
    public ReasonResponse archive(@PathVariable Long id) {
        return service.setArchived(id, true);
    }

    @PutMapping("/{id}/restore")
    public ReasonResponse restore(@PathVariable Long id) {
        return service.setArchived(id, false);
    }
}