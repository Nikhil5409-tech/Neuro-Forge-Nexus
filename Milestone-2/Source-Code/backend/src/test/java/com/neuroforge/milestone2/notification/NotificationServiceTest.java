package com.neuroforge.milestone2.notification;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.project.Project;
import com.neuroforge.milestone2.notification.dto.NotificationResponse;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.sprint.Sprint;
import com.neuroforge.milestone2.task.Task;
import com.neuroforge.milestone2.task.TaskPriority;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {
    @Mock private NotificationRepository notifications;
    @Mock private CurrentUser currentUser;
    @InjectMocks private NotificationService service;

    @Test
    void listReturnsOnlyCurrentUsersNotifications() {
        User recipient = user();
        when(currentUser.requireApproved()).thenReturn(recipient);
        when(notifications.findByRecipient_IdOrderByCreatedAtDesc(recipient.getId())).thenReturn(List.of());

        assertEquals(List.of(), service.listMine());
        verify(notifications).findByRecipient_IdOrderByCreatedAtDesc(recipient.getId());
    }

    @Test
    void userCannotMarkAnotherUsersNotificationRead() {
        User recipient = user();
        UUID notificationId = UUID.randomUUID();
        when(currentUser.requireApproved()).thenReturn(recipient);
        when(notifications.findByIdAndRecipient_Id(notificationId, recipient.getId())).thenReturn(Optional.empty());

        DomainException exception = assertThrows(DomainException.class, () -> service.markRead(notificationId));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void recipientCanMarkTheirNotificationRead() {
        User recipient = user();
        User actor = user();
        Project project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(1), actor);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        Task task = new Task("Task", "Details", project, recipient, actor, TaskPriority.LOW,
                LocalDate.now(), LocalDate.now().plusDays(1));
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());
        Notification notification = new Notification(recipient, actor, task, "ASSIGNED", "Task assigned", "Message");
        ReflectionTestUtils.setField(notification, "id", UUID.randomUUID());
        UUID notificationId = notification.getId();
        when(currentUser.requireApproved()).thenReturn(recipient);
        when(notifications.findByIdAndRecipient_Id(notificationId, recipient.getId()))
                .thenReturn(Optional.of(notification));

        var response = service.markRead(notificationId);

        assertTrue(response.read());
    }

    @Test
    void sprintNotificationsDoNotRequireTaskAndExposeSprintReference() {
        User recipient = user();
        User actor = user();
        Project project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(1), actor);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        Sprint sprint = new Sprint("Sprint Alpha", null, null, project, LocalDate.now(), LocalDate.now().plusDays(1));
        ReflectionTestUtils.setField(sprint, "id", UUID.randomUUID());
        Notification notification = new Notification(
                recipient, actor, sprint, "SPRINT_CREATED", "Sprint created", "A sprint was created.");
        when(currentUser.requireApproved()).thenReturn(recipient);
        when(notifications.findByRecipient_IdOrderByCreatedAtDesc(recipient.getId()))
                .thenReturn(List.of(notification));

        NotificationResponse response = service.listMine().getFirst();

        assertNull(response.taskId());
        assertEquals(sprint.getId(), response.sprintId());
        assertEquals("Sprint Alpha", response.sprintName());
    }

    private User user() {
        User user = new User("Test User", UUID.randomUUID() + "@example.test", "hash",
                Role.DEVELOPER, AccountStatus.APPROVED);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
