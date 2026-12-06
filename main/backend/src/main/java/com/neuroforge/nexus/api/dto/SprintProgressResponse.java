package com.neuroforge.nexus.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record SprintProgressResponse(
        UUID sprintId,
        long totalTasks,
        long completedTasks,
        long remainingTasks,
        BigDecimal completionPercentage
) { }
