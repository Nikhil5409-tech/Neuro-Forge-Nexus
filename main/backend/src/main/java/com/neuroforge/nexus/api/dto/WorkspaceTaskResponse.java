package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.task.ProjectTask;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record WorkspaceTaskResponse(
        UUID id,
        String title,
        String description,
        UUID projectId,
        String projectName,
        UUID sprintId,
        String sprintName,
        UUID assigneeId,
        String assigneeName,
        UUID createdById,
        String createdByName,
        String priority,
        Integer storyPoints,
        String status,
        String assignmentResponseStatus,
        LocalDate startDate,
        LocalDate dueDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static WorkspaceTaskResponse from(ProjectTask task, UUID sprintId, String sprintName) {
        return new WorkspaceTaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getProject().getId(),
                task.getProject().getName(),
                sprintId,
                sprintName,
                task.getAssignee().getId(),
                task.getAssignee().getFullName(),
                task.getCreatedBy().getId(),
                task.getCreatedBy().getFullName(),
                task.getPriority().name(),
                task.getStoryPoints(),
                task.getWorkflowStatus().name(),
                task.getAssignmentResponseStatus().name(),
                task.getStartDate(),
                task.getDeadline(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
