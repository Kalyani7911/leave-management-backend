package com.example.leave_management.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.leave_management.entity.GovernmentHoliday;

public interface GovernmentHolidayRepository extends JpaRepository<GovernmentHoliday, Long> {

    List<GovernmentHoliday> findByHolidayDateBetweenOrderByHolidayDate(LocalDate from, LocalDate to);

    boolean existsByHolidayDate(LocalDate holidayDate);
}