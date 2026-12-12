package com.example.leave_management.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.CurrentUser;
import com.example.leave_management.dto.EmployeeImportResult;
import com.example.leave_management.dto.ImportResult;
import com.example.leave_management.entity.Department;
import com.example.leave_management.entity.Employee;
import com.example.leave_management.entity.EmployeeType;
import com.example.leave_management.entity.ReasonOption;
import com.example.leave_management.entity.Role;
import com.example.leave_management.repository.DepartmentRepository;
import com.example.leave_management.repository.EmployeeRepository;
import com.example.leave_management.repository.ReasonOptionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class EmployeeImportService {

    private static final int MAX_ROWS = 200;
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy-M-d"),
            DateTimeFormatter.ofPattern("d-M-yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"));

    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final PasswordEncoder passwordEncoder;
    private final ReasonOptionRepository reasonRepo;

    private record PendingOffboard(int row, Employee employee, LocalDate date, String reason) {
    }

    // columns: name, email, department, role, manager_employee_id,
    // temporary_password,
    // employee_type (optional), onboarding_date (optional)
    public EmployeeImportResult onboard(List<String[]> rows) {
        if (rows.size() > MAX_ROWS + 1) {
            return failure("The file has more than " + MAX_ROWS + " rows. Please split it into smaller files.");
        }

        List<ImportResult.RowError> errors = new ArrayList<>();
        List<Employee> toSave = new ArrayList<>();
        Set<String> emailsInFile = new HashSet<>();
        int lastNumber = employeeRepo.maxCodeNumber();

        for (int i = 0; i < rows.size(); i++) {
            String[] cells = rows.get(i);
            if (isEmptyRow(cells) || (i == 0 && cells[0].trim().equalsIgnoreCase("name"))) {
                continue;
            }
            try {
                toSave.add(buildEmployee(cells, emailsInFile, lastNumber + toSave.size() + 1));
            } catch (IllegalArgumentException ex) {
                errors.add(new ImportResult.RowError(i + 1, ex.getMessage()));
            }
        }

        if (!errors.isEmpty()) {
            return new EmployeeImportResult(0, List.of(), errors);
        }
        if (toSave.isEmpty()) {
            return failure("The file has no employees.");
        }
        List<EmployeeImportResult.Created> created = employeeRepo.saveAll(toSave).stream()
                .map(e -> new EmployeeImportResult.Created(e.getEmployeeCode(), e.getName()))
                .toList();
        return new EmployeeImportResult(created.size(), created, List.of());
    }

    // columns: employee_id, last_working_date, reason
    public EmployeeImportResult offboard(List<String[]> rows, CurrentUser user) {
        if (rows.size() > MAX_ROWS + 1) {
            return failure("The file has more than " + MAX_ROWS + " rows. Please split it into smaller files.");
        }

        List<ImportResult.RowError> errors = new ArrayList<>();
        List<PendingOffboard> pending = new ArrayList<>();
        Set<String> codes = new HashSet<>();

        for (int i = 0; i < rows.size(); i++) {
            String[] cells = rows.get(i);
            if (isEmptyRow(cells) || (i == 0 && isOffboardHeader(cells[0]))) {
                continue;
            }
            try {
                if (cells.length < 3) {
                    throw new IllegalArgumentException(
                            "Expected 3 columns: employee_id, last_working_date, reason");
                }
                String code = cells[0].trim().toUpperCase();
                Employee employee = employeeRepo.findByEmployeeCode(code)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Unknown employee ID '" + cells[0].trim() + "'"));
                if (!employee.isActive()) {
                    throw new IllegalArgumentException(code + " is already offboarded");
                }
                                if (employee.getRole() == Role.HR && user.role() != Role.ADMIN) {
                    throw new IllegalArgumentException("Only the Admin can offboard an HR user");
                }
                if (employee.getId().equals(user.id())) {
                    throw new IllegalArgumentException("You cannot offboard yourself");
                }
                if (!codes.add(code)) {
                    throw new IllegalArgumentException(code + " appears more than once in this file");
                }
                String reasonText = cells[2].trim();
                ReasonOption reason = reasonRepo
                        .findFirstByKindAndLabelIgnoreCaseAndArchivedFalse("OFFBOARD", reasonText)
                        .orElseThrow(() -> new IllegalArgumentException("Unknown offboarding reason '"
                                + reasonText + "'. Use one from Dropdown list details"));
                pending.add(new PendingOffboard(i + 1, employee, parseDate(cells[1]), reason.getLabel()));
            } catch (IllegalArgumentException ex) {
                errors.add(new ImportResult.RowError(i + 1, ex.getMessage()));
            }
        }

        // a manager with active team members cannot leave, unless the team leaves in
        // the same file
        for (PendingOffboard p : pending) {
            List<String> blocking = employeeRepo.findByManagerIdAndActiveTrue(p.employee().getId()).stream()
                    .filter(r -> !codes.contains(r.getEmployeeCode()))
                    .map(Employee::getName)
                    .toList();
            if (!blocking.isEmpty()) {
                errors.add(new ImportResult.RowError(p.row(), p.employee().getEmployeeCode()
                        + " still has active team members (" + String.join(", ", blocking)
                        + "). Include them in the same file, or reassign them first."));
            }
        }

        if (!errors.isEmpty()) {
            return new EmployeeImportResult(0, List.of(), errors);
        }
        if (pending.isEmpty()) {
            return failure("The file has no employees.");
        }

        List<EmployeeImportResult.Created> done = new ArrayList<>();
        for (PendingOffboard p : pending) {
            p.employee().setActive(false);
            p.employee().setLastWorkingDate(p.date());
            p.employee().setOffboardReason(p.reason());
            employeeRepo.save(p.employee());
            done.add(new EmployeeImportResult.Created(p.employee().getEmployeeCode(), p.employee().getName()));
        }
        return new EmployeeImportResult(done.size(), done, List.of());
    }

    private Employee buildEmployee(String[] cells, Set<String> emailsInFile, int number) {
        if (cells.length < 6) {
            throw new IllegalArgumentException(
                    "Expected 6 columns: name, email, department, role, manager_employee_id, temporary_password");
        }
        String name = cells[0].trim();
        String email = cells[1].trim().toLowerCase();
        String password = cells[5].trim();

        if (name.isEmpty()) {
            throw new IllegalArgumentException("name is required");
        }
        if (!EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("Invalid email '" + cells[1].trim() + "'");
        }
        if (employeeRepo.existsByEmailIgnoreCase(email) || !emailsInFile.add(email)) {
            throw new IllegalArgumentException("The email " + email + " is already used");
        }
        Department department = departmentRepo.findByNameIgnoreCase(cells[2].trim())
                .orElseThrow(() -> new IllegalArgumentException("Unknown department '" + cells[2].trim() + "'"));

        Role role;
        try {
            role = Role.valueOf(cells[3].trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Role must be EMPLOYEE or MANAGER");
        }
        if (role == Role.ADMIN || role == Role.HR) {
            throw new IllegalArgumentException("HR and Admin users can only be created by the Admin");
        }

        Employee manager = null;
        String managerCode = cells[4].trim().toUpperCase();
        if (!managerCode.isEmpty()) {
            manager = employeeRepo.findByEmployeeCode(managerCode)
                    .filter(Employee::isActive)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Unknown or inactive manager ID '" + managerCode + "'"));
        }
        if (password.length() < 8) {
            throw new IllegalArgumentException("temporary_password must have at least 8 characters");
        }

        Employee employee = new Employee();
        employee.setName(name);
        employee.setEmail(email);
        employee.setDepartment(department);
        employee.setRole(role);
        employee.setManager(manager);
        employee.setEmployeeCode(String.format("EMP%03d", number));
        employee.setPasswordHash(passwordEncoder.encode(password));
        employee.setActive(true);

        String typeText = cells.length > 6 ? cells[6].trim() : "";
        if (!typeText.isEmpty()) {
            try {
                employee.setEmployeeType(EmployeeType.valueOf(typeText.toUpperCase()));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(
                        "employee_type must be PERMANENT, CONTRACT, INTERN or CONSULTANT");
            }
        }
        String dateText = cells.length > 7 ? cells[7].trim() : "";
        employee.setJoiningDate(dateText.isEmpty() ? LocalDate.now() : parseDate(dateText));

        String remarkText = cells.length > 8 ? cells[8].trim() : "";
        if (!remarkText.isEmpty()) {
            for (String part : remarkText.split(";")) {
                String label = part.trim();
                if (label.isEmpty()) {
                    continue;
                }
                ReasonOption option = reasonRepo
                        .findFirstByKindAndLabelIgnoreCaseAndArchivedFalse("REMARK", label)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Unknown remark '" + label + "'. Use one from Dropdown list details"));
                employee.getRemarks().add(option);
            }
        }
        employee.setRemarksSubmitted(true);
        return employee;
    }

    private static LocalDate parseDate(String text) {
        String value = text.trim();
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        throw new IllegalArgumentException(
                "Invalid date '" + value + "'. Use the format yyyy-MM-dd, for example 2026-12-31");
    }

    private static boolean isOffboardHeader(String first) {
        return first.trim().equalsIgnoreCase("employee_id") || first.trim().equalsIgnoreCase("employee id");
    }

    private static boolean isEmptyRow(String[] cells) {
        for (String cell : cells) {
            if (cell != null && !cell.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static EmployeeImportResult failure(String message) {
        return new EmployeeImportResult(0, List.of(), List.of(new ImportResult.RowError(0, message)));
    }
}