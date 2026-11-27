package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.project.Project;

import java.time.LocalDate;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        String name,
        String description,
        LocalDate startDate,
        LocalDate deadline,
        String status,
        int progress,
        String managerName,
        boolean acknowledged
) {
    public static ProjectResponse from(Project project, long taskCount, long completedCount) {
        int progress = taskCount == 0 ? 0 : (int) Math.round((double) completedCount * 100 / taskCount);
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getStartDate(),
                project.getDeadline(),
                project.getStatus().name(),
                progress,
                project.getManager().getFullName(),
                project.isAcknowledged()
        );
    }
}
