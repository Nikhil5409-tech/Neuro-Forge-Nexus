package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.task.ProjectTask;

import java.time.LocalDate;
import java.util.UUID;

public record TaskResponse(
        UUID id,
        String title,
        String description,
        String priority,
        Integer storyPoints,
        String status,
        LocalDate deadline,
        String projectName,
        String assigneeName,
        LocalDate startDate,
        String workflowStatus,
        String assignmentResponseStatus,
        boolean archived,
        UUID sprintId,
        String sprintName,
        UUID projectId,
        UUID assigneeId,
        UUID createdById,
        String createdByName,
        LocalDate dueDate,
        java.time.Instant createdAt,
        java.time.Instant updatedAt
) {
    public static TaskResponse from(ProjectTask task) {
        return from(task, null, null);
    }

    public static TaskResponse from(ProjectTask task, UUID sprintId, String sprintName) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getPriority().name(),
                task.getStoryPoints(),
                task.getStatus().name(),
                task.getDeadline(),
                task.getProject().getName(),
                task.getAssignee().getFullName(),
                task.getStartDate(),
                task.getWorkflowStatus().name(),
                task.getAssignmentResponseStatus().name(),
                task.getArchivedAt() != null,
                sprintId,
                sprintName,
                task.getProject().getId(),
                task.getAssignee().getId(),
                task.getCreatedBy().getId(),
                task.getCreatedBy().getFullName(),
                task.getDeadline(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
