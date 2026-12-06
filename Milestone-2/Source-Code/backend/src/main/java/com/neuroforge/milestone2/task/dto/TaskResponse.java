package com.neuroforge.milestone2.task.dto;

import com.neuroforge.milestone2.task.AssignmentResponseStatus;
import com.neuroforge.milestone2.task.Task;
import com.neuroforge.milestone2.task.TaskPriority;
import com.neuroforge.milestone2.task.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TaskResponse(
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
        TaskPriority priority,
        TaskStatus status,
        AssignmentResponseStatus assignmentResponseStatus,
        LocalDate startDate,
        LocalDate dueDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static TaskResponse from(Task task) {
        return from(task, null, null);
    }

    public static TaskResponse from(Task task, UUID sprintId, String sprintName) {
        return new TaskResponse(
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
                task.getPriority(),
                task.getStatus(),
                task.getAssignmentResponseStatus(),
                task.getStartDate(),
                task.getDueDate(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
