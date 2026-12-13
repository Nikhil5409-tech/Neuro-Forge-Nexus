package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.project.Project;

import java.time.LocalDate;
import java.time.Instant;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        String name,
        String description,
        String repositoryUrl,
        LocalDate startDate,
        LocalDate deadline,
        LocalDate expectedEndDate,
        String status,
        int progress,
        String managerName,
        boolean acknowledged,
        String assignmentStatus,
        String workspaceStatus,
        String ciProvisioningStatus,
        String ciProvisioningError,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProjectResponse from(Project project, long taskCount, long completedCount) {
        int progress = taskCount == 0 ? 0 : (int) Math.round((double) completedCount * 100 / taskCount);
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getRepositoryUrl(),
                project.getStartDate(),
                project.getDeadline(),
                project.getDeadline(),
                project.getStatus().name(),
                progress,
                project.getManager().getFullName(),
                project.isAcknowledged(),
                project.getAssignmentStatus().name(),
                project.getWorkspaceStatus().name(),
                project.getCiProvisioningStatus().name(),
                project.getCiProvisioningError(),
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }
}