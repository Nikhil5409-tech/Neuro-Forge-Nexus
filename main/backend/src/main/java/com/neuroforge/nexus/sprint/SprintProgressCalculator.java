package com.neuroforge.nexus.sprint;

import com.neuroforge.nexus.api.dto.SprintProgressResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Component
public class SprintProgressCalculator {
    public SprintProgressResponse calculate(UUID sprintId, long totalTasks, long completedTasks) {
        long boundedTotal = Math.max(totalTasks, 0);
        long boundedCompleted = Math.min(Math.max(completedTasks, 0), boundedTotal);
        BigDecimal percentage = boundedTotal == 0
                ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(boundedCompleted).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(boundedTotal), 2, RoundingMode.HALF_UP);
        return new SprintProgressResponse(
                sprintId,
                boundedTotal,
                boundedCompleted,
                boundedTotal - boundedCompleted,
                percentage
        );
    }
}
