package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.project.ProjectAssignmentHistory;

import java.time.Instant;
import java.util.UUID;

public record ProjectAssignmentHistoryResponse(
        UUID id,
        String previousManagerName,
        String newManagerName,
        String changedByName,
        Instant changedAt,
        String assignedByName,
        Instant occurredAt
) {
    public static ProjectAssignmentHistoryResponse from(ProjectAssignmentHistory history) {
        return new ProjectAssignmentHistoryResponse(
                history.getId(),
                history.getPreviousManager() == null ? null : history.getPreviousManager().getFullName(),
                history.getNewManager().getFullName(),
                history.getChangedBy().getFullName(),
                history.getChangedAt(),
                history.getChangedBy().getFullName(),
                history.getChangedAt()
        );
    }
}
