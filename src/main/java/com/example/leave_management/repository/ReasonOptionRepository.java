package com.example.leave_management.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.leave_management.entity.ReasonOption;

public interface ReasonOptionRepository extends JpaRepository<ReasonOption, Long> {

    List<ReasonOption> findByArchivedFalseOrderByKindAscCategoryAscSortOrderAscIdAsc();

    List<ReasonOption> findAllByOrderByKindAscCategoryAscSortOrderAscIdAsc();

    boolean existsByKindAndCategoryAndLabelIgnoreCase(String kind, String category, String label);

    Optional<ReasonOption> findFirstByKindAndLabelIgnoreCaseAndArchivedFalse(String kind, String label);
}