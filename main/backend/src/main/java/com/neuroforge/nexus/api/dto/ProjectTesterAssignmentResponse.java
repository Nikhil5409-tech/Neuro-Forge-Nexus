package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.project.ProjectTesterAssignment;

import java.time.Instant;
import java.util.UUID;

public record ProjectTesterAssignmentResponse(
        UUID userId,
        String fullName,
        String email,
        Instant assignedAt,
        String assignedByName
) {
    public static ProjectTesterAssignmentResponse from(ProjectTesterAssignment assignment) {
        return new ProjectTesterAssignmentResponse(
                assignment.getUser().getId(),
                assignment.getUser().getFullName(),
                assignment.getUser().getEmail(),
                assignment.getAssignedAt(),
                assignment.getAssignedBy().getFullName()
        );
    }
}
