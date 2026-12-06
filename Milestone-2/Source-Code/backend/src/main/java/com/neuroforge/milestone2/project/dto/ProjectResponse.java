package com.neuroforge.milestone2.project.dto;

import com.neuroforge.milestone2.project.Project;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        String name,
        String description,
        LocalDate startDate,
        LocalDate expectedEndDate,
        String status,
        String managerName,
        String assignmentStatus,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProjectResponse from(Project project, String managerName, String assignmentStatus) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getStartDate(),
                project.getExpectedEndDate(),
                project.getStatus().name(),
                managerName,
                assignmentStatus,
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }
}
