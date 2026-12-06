package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.notification.Notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        String title,
        String message,
        String actorName,
        Instant createdAt,
        boolean read,
        UUID actorId,
        UUID taskId,
        String taskTitle,
        UUID sprintId,
        String sprintName,
        String eventType
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getActor() == null ? null : notification.getActor().getFullName(),
                notification.getCreatedAt(),
                notification.isRead(),
                notification.getActor() == null ? null : notification.getActor().getId(),
                notification.getTask() == null ? null : notification.getTask().getId(),
                notification.getTask() == null ? null : notification.getTask().getTitle(),
                notification.getSprint() == null ? null : notification.getSprint().getId(),
                notification.getSprint() == null ? null : notification.getSprint().getName(),
                notification.getEventType()
        );
    }
}
