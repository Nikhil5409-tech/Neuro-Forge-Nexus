package com.neuroforge.milestone2.sprint.dto;

import com.neuroforge.milestone2.sprint.SprintStatus;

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
        SprintStatus status,
        long totalTasks,
        long completedTasks,
        long remainingTasks,
        BigDecimal completionPercentage,
        Instant createdAt,
        Instant updatedAt
) {
}
