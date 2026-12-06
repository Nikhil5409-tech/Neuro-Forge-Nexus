package com.neuroforge.milestone2.notification;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.notification.dto.NotificationResponse;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.sprint.Sprint;
import com.neuroforge.milestone2.user.User;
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

    @Transactional
    public void create(User recipient, User actor, com.neuroforge.milestone2.task.Task task,
                       String eventType, String title, String message) {
        notifications.save(new Notification(recipient, actor, task, eventType, title, message));
    }

    @Transactional
    public void createSprint(
            User recipient,
            User actor,
            Sprint sprint,
            String eventType,
            String title,
            String message
    ) {
        notifications.save(new Notification(recipient, actor, sprint, eventType, title, message));
    }

    @Transactional
    public List<NotificationResponse> listMine() {
        User actor = currentUser.requireApproved();
        return notifications.findByRecipient_IdOrderByCreatedAtDesc(actor.getId()).stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional
    public NotificationResponse markRead(UUID notificationId) {
        User actor = currentUser.requireApproved();
        Notification notification = notifications.findByIdAndRecipient_Id(notificationId, actor.getId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Notification was not found."));
        notification.markRead();
        return NotificationResponse.from(notification);
    }
}
