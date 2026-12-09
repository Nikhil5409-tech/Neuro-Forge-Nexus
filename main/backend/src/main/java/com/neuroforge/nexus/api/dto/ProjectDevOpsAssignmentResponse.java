package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.project.ProjectDevOpsAssignment;

import java.time.Instant;
import java.util.UUID;

public record ProjectDevOpsAssignmentResponse(
        UUID userId,
        String fullName,
        String email,
        Instant assignedAt,
        String assignedByName
) {
    public static ProjectDevOpsAssignmentResponse from(ProjectDevOpsAssignment assignment) {
        return new ProjectDevOpsAssignmentResponse(
                assignment.getUser().getId(),
                assignment.getUser().getFullName(),
                assignment.getUser().getEmail(),
                assignment.getAssignedAt(),
                assignment.getAssignedBy().getFullName()
        );
    }
}
