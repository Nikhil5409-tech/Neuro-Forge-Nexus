package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.task.TaskHistory;

import java.time.Instant;
import java.util.UUID;

public record TaskHistoryResponse(
        UUID id,
        UUID taskId,
        UUID actorId,
        String actorName,
        String eventType,
        String previousValue,
        String newValue,
        String details,
        String description,
        Instant occurredAt
) {
    public static TaskHistoryResponse from(TaskHistory history) {
        return new TaskHistoryResponse(
                history.getId(),
                history.getTask().getId(),
                history.getActor() == null ? null : history.getActor().getId(),
                history.getActor() == null ? null : history.getActor().getFullName(),
                history.getEventType(),
                history.getPreviousValue(),
                history.getNewValue(),
                history.getDetails(),
                history.getDetails(),
                history.getOccurredAt()
        );
    }
}
