package com.example.leave_management.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.CreateHrRequest;
import com.example.leave_management.dto.EmployeeResponse;
import com.example.leave_management.entity.Department;
import com.example.leave_management.entity.Employee;
import com.example.leave_management.entity.Role;
import com.example.leave_management.exception.BusinessRuleException;
import com.example.leave_management.repository.DepartmentRepository;
import com.example.leave_management.repository.EmployeeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminService {

    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final PasswordEncoder passwordEncoder;
    private final EmployeeService employeeService;

    public List<EmployeeResponse> hrUsers() {
        return employeeRepo.findByRole(Role.HR).stream()
                .sorted(Comparator.comparing(Employee::getEmployeeCode))
                .map(employeeService::toResponse)
                .toList();
    }

    @Transactional
    public EmployeeResponse createHr(CreateHrRequest request) {
        String email = request.email().trim().toLowerCase();
        if (employeeRepo.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("The email " + email + " is already used");
        }
        Department department = departmentRepo.findByNameIgnoreCase(request.department().trim())
                .orElseThrow(() -> new BusinessRuleException(
                        "Unknown department '" + request.department().trim() + "'"));

        Employee hr = new Employee();
        hr.setName(request.name().trim());
        hr.setEmail(email);
        hr.setDepartment(department);
        hr.setRole(Role.HR);
        hr.setManager(null);
        hr.setEmployeeCode(String.format("EMP%03d", employeeRepo.maxCodeNumber() + 1));
        hr.setPasswordHash(passwordEncoder.encode(request.password()));
        hr.setActive(true);
        return employeeService.toResponse(employeeRepo.save(hr));
    }
}