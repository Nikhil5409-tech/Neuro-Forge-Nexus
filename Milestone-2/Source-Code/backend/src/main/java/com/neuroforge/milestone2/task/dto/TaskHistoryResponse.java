package com.neuroforge.milestone2.task.dto;

import com.neuroforge.milestone2.task.TaskEventType;
import com.neuroforge.milestone2.task.TaskHistory;

import java.time.Instant;
import java.util.UUID;

public record TaskHistoryResponse(
        UUID id,
        UUID taskId,
        UUID actorId,
        String actorName,
        TaskEventType eventType,
        String previousValue,
        String newValue,
        String description,
        Instant occurredAt
) {
    public static TaskHistoryResponse from(TaskHistory history) {
        return new TaskHistoryResponse(
                history.getId(),
                history.getTask().getId(),
                history.getActor().getId(),
                history.getActor().getFullName(),
                history.getEventType(),
                history.getPreviousValue(),
                history.getNewValue(),
                history.getDescription(),
                history.getOccurredAt()
        );
    }
}
