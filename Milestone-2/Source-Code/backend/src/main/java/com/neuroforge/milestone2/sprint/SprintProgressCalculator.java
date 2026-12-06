package com.neuroforge.milestone2.sprint;

import com.neuroforge.milestone2.task.TaskStatus;
import com.neuroforge.milestone2.sprint.dto.SprintProgressResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class SprintProgressCalculator {
    private final SprintTaskRepository sprintTasks;

    public SprintProgressCalculator(SprintTaskRepository sprintTasks) {
        this.sprintTasks = sprintTasks;
    }

    public Map<UUID, SprintProgressResponse> calculate(Collection<Sprint> sprints) {
        List<UUID> sprintIds = sprints.stream().map(Sprint::getId).toList();
        if (sprintIds.isEmpty()) return Map.of();

        Map<UUID, SprintProgressResponse> progress = new HashMap<>();
        for (SprintTaskProgressView row : sprintTasks.calculateProgress(sprintIds, TaskStatus.DONE)) {
            long total = row.getTotalTasks();
            long completed = row.getCompletedTasks();
            progress.put(row.getSprintId(), response(row.getSprintId(), total, completed));
        }
        for (UUID sprintId : sprintIds) {
            progress.computeIfAbsent(sprintId, id -> response(id, 0, 0));
        }
        return progress;
    }

    private static SprintProgressResponse response(UUID sprintId, long total, long completed) {
        BigDecimal percentage = total == 0
                ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(completed).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        return new SprintProgressResponse(sprintId, total, completed, total - completed, percentage);
    }
}
