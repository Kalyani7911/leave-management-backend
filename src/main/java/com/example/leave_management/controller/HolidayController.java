package com.example.leave_management.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.leave_management.dto.CurrentUser;
import com.example.leave_management.dto.HolidayResponse;
import com.example.leave_management.service.HolidayService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/holidays")
@RequiredArgsConstructor
public class HolidayController {

    private final HolidayService service;

    @GetMapping
    public List<HolidayResponse> list(@RequestParam(required = false) Integer year,
            @AuthenticationPrincipal Jwt jwt) {
        return service.list(year, CurrentUser.from(jwt));
    }

    @PutMapping("/{id}/avail")
    public HolidayResponse avail(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.choose(id, true, CurrentUser.from(jwt));
    }

    @PutMapping("/{id}/not-avail")
    public HolidayResponse notAvail(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.choose(id, false, CurrentUser.from(jwt));
    }

    @PutMapping("/{id}/submit")
    public HolidayResponse submit(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.submit(id, CurrentUser.from(jwt));
    }
}