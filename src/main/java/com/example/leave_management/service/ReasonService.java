package com.example.leave_management.service;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave_management.dto.ReasonRequest;
import com.example.leave_management.dto.ReasonResponse;
import com.example.leave_management.entity.LeaveType;
import com.example.leave_management.entity.ReasonOption;
import com.example.leave_management.exception.BusinessRuleException;
import com.example.leave_management.exception.ResourceNotFoundException;
import com.example.leave_management.repository.LeaveTypeRepository;
import com.example.leave_management.repository.ReasonOptionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReasonService {

    private static final Set<String> KINDS = Set.of("APPROVE", "REJECT", "HR_APPROVE", "HR_REJECT", "REQUEST", "REMARK",
            "OFFBOARD");

    private final ReasonOptionRepository repo;
    private final LeaveTypeRepository typeRepo;

    public List<ReasonResponse> active() {
        return repo.findByArchivedFalseOrderByKindAscCategoryAscSortOrderAscIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    public List<ReasonResponse> all() {
        return repo.findAllByOrderByKindAscCategoryAscSortOrderAscIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ReasonResponse add(ReasonRequest req) {
        String kind = req.kind().trim().toUpperCase();
        if (!KINDS.contains(kind)) {
            throw new BusinessRuleException("Unknown list");
        }

        String category = null;
        if (kind.equals("REQUEST")) {
            String wanted = req.category() == null ? "" : req.category().trim();
            LeaveType type = typeRepo.findByNameIgnoreCase(wanted)
                    .orElseThrow(() -> new BusinessRuleException("Choose a leave category for this reason"));
            if ("Government Holiday".equalsIgnoreCase(type.getName())) {
                throw new BusinessRuleException("Government Holiday uses the holiday list, not reasons");
            }
            category = type.getName();
        }

        String label = req.label().trim();
        if (label.length() < 2) {
            throw new BusinessRuleException("The reason is too short");
        }
        if (label.equalsIgnoreCase("Other")) {
            throw new BusinessRuleException("'Other' is always available and does not need to be added");
        }
        if (repo.existsByKindAndCategoryAndLabelIgnoreCase(kind, category, label)) {
            throw new BusinessRuleException(
                    "This reason already exists. If it is archived, restore it instead.");
        }

        ReasonOption option = new ReasonOption();
        option.setKind(kind);
        option.setCategory(category);
        option.setLabel(label);
        return toResponse(repo.save(option));
    }

    @Transactional
    public ReasonResponse setArchived(Long id, boolean archived) {
        ReasonOption option = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reason not found"));
        option.setArchived(archived);
        return toResponse(option);
    }

    private ReasonResponse toResponse(ReasonOption o) {
        return new ReasonResponse(o.getId(), o.getKind(), o.getCategory(), o.getLabel(), o.isArchived());
    }
}