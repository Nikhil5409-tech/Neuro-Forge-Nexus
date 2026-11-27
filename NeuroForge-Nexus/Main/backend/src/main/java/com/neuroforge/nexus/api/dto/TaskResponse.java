package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.task.ProjectTask;

import java.time.LocalDate;
import java.util.UUID;

public record TaskResponse(
        UUID id,
        String title,
        String description,
        String priority,
        String status,
        LocalDate deadline,
        String projectName,
        String assigneeName
) {
    public static TaskResponse from(ProjectTask task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getPriority().name(),
                task.getStatus().name(),
                task.getDeadline(),
                task.getProject().getName(),
                task.getAssignee().getFullName()
        );
    }
}
