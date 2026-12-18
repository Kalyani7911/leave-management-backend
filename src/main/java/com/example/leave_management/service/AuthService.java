package com.example.leave_management.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.LoginRequest;
import com.example.leave_management.dto.LoginResponse;
import com.example.leave_management.dto.ResetPasswordRequest;
import com.example.leave_management.entity.Employee;
import com.example.leave_management.exception.BusinessRuleException;
import com.example.leave_management.exception.UnauthorizedException;
import com.example.leave_management.repository.EmployeeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

        private static final int MAX_ATTEMPTS = 5;
        private static final long LOCK_MINUTES = 15;

        private final EmployeeRepository employeeRepo;
        private final PasswordEncoder passwordEncoder;
        private final JwtEncoder jwtEncoder;

        // wrong reset attempts per employee ID (kept in memory)
        private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

        @Value("${app.jwt.expiry-minutes}")
        private long expiryMinutes;

        public LoginResponse login(LoginRequest request) {
                Employee employee = employeeRepo
                                .findByEmployeeCode(request.employeeCode().trim().toUpperCase())
                                .filter(Employee::isActive)
                                .orElseThrow(() -> new UnauthorizedException("Invalid employee ID or password"));

                if (!passwordEncoder.matches(request.password(), employee.getPasswordHash())) {
                        throw new UnauthorizedException("Invalid employee ID or password");
                }

                Instant now = Instant.now();
                JwtClaimsSet claims = JwtClaimsSet.builder()
                                .subject(String.valueOf(employee.getId()))
                                .issuedAt(now)
                                .expiresAt(now.plus(expiryMinutes, ChronoUnit.MINUTES))
                                .claim("role", employee.getRole().name())
                                .claim("name", employee.getName())
                                .build();

                String token = jwtEncoder
                                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                                .getTokenValue();

                return new LoginResponse(token, employee.getId(), employee.getEmployeeCode(),
                                employee.getName(), employee.getRole(), employee.getDepartment().getName());
        }

        @Transactional
        public void resetPassword(ResetPasswordRequest request) {
                String code = request.employeeCode().trim().toUpperCase();
                if (isLocked(code)) {
                        throw new BusinessRuleException(
                                        "Too many wrong attempts. Please try again after 15 minutes, or ask HR for help.");
                }

                Employee employee = employeeRepo.findByEmployeeCode(code).filter(Employee::isActive).orElse(null);
                boolean matches = employee != null
                                && employee.getEmail().equalsIgnoreCase(request.email().trim());

                if (!matches) {
                        recordFailure(code);
                        throw new BusinessRuleException("The details do not match our records");
                }

                failures.remove(code);
                employee.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        }

        private boolean isLocked(String code) {
                Deque<Instant> list = failures.get(code);
                if (list == null) {
                        return false;
                }
                Instant cutoff = Instant.now().minus(LOCK_MINUTES, ChronoUnit.MINUTES);
                synchronized (list) {
                        list.removeIf(t -> t.isBefore(cutoff));
                        return list.size() >= MAX_ATTEMPTS;
                }
        }

        private void recordFailure(String code) {
                Deque<Instant> list = failures.computeIfAbsent(code, k -> new ArrayDeque<>());
                synchronized (list) {
                        list.add(Instant.now());
                }
        }
}