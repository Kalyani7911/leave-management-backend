package com.example.leave_management.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.example.leave_management.entity.Employee;
import com.example.leave_management.entity.Role;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByEmail(String email);

    Optional<Employee> findByEmployeeCode(String employeeCode);

    boolean existsByEmailIgnoreCase(String email);

    List<Employee> findByActiveTrue();

    List<Employee> findByActiveFalse();

    List<Employee> findByManagerIdAndActiveTrue(Long managerId);

    List<Employee> findByRole(Role role);

    @Query(value = "select coalesce(max(cast(substring(employee_code from 4) as integer)), 0) from employees", nativeQuery = true)
    int maxCodeNumber();
}