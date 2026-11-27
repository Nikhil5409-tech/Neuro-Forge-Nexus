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
        boolean read
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getActor() == null ? null : notification.getActor().getFullName(),
                notification.getCreatedAt(),
                notification.isRead()
        );
    }
}
