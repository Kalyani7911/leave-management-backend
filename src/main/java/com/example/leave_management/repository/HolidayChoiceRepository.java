package com.example.leave_management.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.leave_management.entity.HolidayChoice;

public interface HolidayChoiceRepository extends JpaRepository<HolidayChoice, Long> {

    List<HolidayChoice> findByEmployeeId(Long employeeId);

    Optional<HolidayChoice> findByEmployeeIdAndHolidayId(Long employeeId, Long holidayId);
}