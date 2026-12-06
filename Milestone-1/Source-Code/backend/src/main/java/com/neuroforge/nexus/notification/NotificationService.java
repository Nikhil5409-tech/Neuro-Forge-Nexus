package com.neuroforge.nexus.notification;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.NotificationResponse;
import com.neuroforge.nexus.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final CurrentUser currentUser;

    public NotificationService(NotificationRepository notifications, CurrentUser currentUser) {
        this.notifications = notifications;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listMine() {
        return notifications.findByRecipientIdOrderByCreatedAtDesc(currentUser.require().getId())
                .stream().map(NotificationResponse::from).toList();
    }

    @Transactional
    public void markRead(UUID notificationId) {
        Notification notification = notifications.findByIdAndRecipientId(notificationId, currentUser.require().getId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Notification not found."));
        notification.markRead();
    }

    @Transactional
    public void markAllRead() {
        notifications.findByRecipientIdAndReadFalse(currentUser.require().getId()).forEach(Notification::markRead);
    }
}
