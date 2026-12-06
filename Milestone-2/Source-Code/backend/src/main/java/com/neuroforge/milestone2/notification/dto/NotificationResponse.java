package com.neuroforge.milestone2.notification.dto;

import com.neuroforge.milestone2.notification.Notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        UUID taskId,
        String taskTitle,
        UUID sprintId,
        String sprintName,
        UUID actorId,
        String actorName,
        String eventType,
        String title,
        String message,
        boolean read,
        Instant createdAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getTask() == null ? null : notification.getTask().getId(),
                notification.getTask() == null ? null : notification.getTask().getTitle(),
                notification.getSprint() == null ? null : notification.getSprint().getId(),
                notification.getSprint() == null ? null : notification.getSprint().getName(),
                notification.getActor().getId(),
                notification.getActor().getFullName(),
                notification.getEventType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}
