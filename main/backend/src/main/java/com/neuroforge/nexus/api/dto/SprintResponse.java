package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.sprint.Sprint;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SprintResponse(
        UUID id,
        String name,
        String goal,
        String description,
        UUID projectId,
        String projectName,
        LocalDate startDate,
        LocalDate endDate,
        String status,
        long totalTasks,
        long completedTasks,
        long remainingTasks,
        BigDecimal completionPercentage,
        Instant createdAt,
        Instant updatedAt
) {
    public static SprintResponse from(Sprint sprint, long total, long completed) {
        BigDecimal percentage = total == 0 ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(completed).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 2, java.math.RoundingMode.HALF_UP);
        return new SprintResponse(
                sprint.getId(), sprint.getName(), sprint.getGoal(), sprint.getDescription(),
                sprint.getProject().getId(), sprint.getProject().getName(), sprint.getStartDate(),
                sprint.getEndDate(), sprint.getStatus().name(), total, completed, total - completed,
                percentage, sprint.getCreatedAt(), sprint.getUpdatedAt()
        );
    }
}
