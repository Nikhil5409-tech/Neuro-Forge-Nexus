package com.neuroforge.milestone2.sprint.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record SprintProgressResponse(
        UUID sprintId,
        long totalTasks,
        long completedTasks,
        long remainingTasks,
        BigDecimal completionPercentage
) {
}
