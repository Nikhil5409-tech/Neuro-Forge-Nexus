package com.neuroforge.nexus.task;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.TaskRequest;
import com.neuroforge.nexus.api.dto.TaskWorkflowStatusRequest;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.project.ProjectMemberRepository;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.project.WorkspaceProjectStatus;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.sprint.SprintTaskRepository;
import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceAuthorizationTest {
    @Mock private ProjectTaskRepository tasks;
    @Mock private TaskHistoryRepository histories;
    @Mock private ProjectRepository projects;
    @Mock private ProjectMemberRepository members;
    @Mock private UserRepository users;
    @Mock private NotificationRepository notifications;
    @Mock private CurrentUser currentUser;
    @Mock private SprintTaskRepository sprintTasks;

    @InjectMocks
    private TaskService taskService;

    @Test
    void adminCannotCreateTasks() {
        UUID projectId = UUID.randomUUID();
        when(currentUser.require()).thenReturn(user(Role.ADMIN));
        when(projects.findByIdAndArchivedAtIsNull(projectId)).thenReturn(Optional.of(mock(Project.class)));

        DomainException error = assertThrows(DomainException.class, () -> taskService.create(new TaskRequest(
                projectId, "Task", "Description", UUID.randomUUID(), Priority.MEDIUM,
                LocalDate.now().plusDays(1), null, 3
        )));

        assertEquals(403, error.getStatus().value());
        verify(tasks, never()).save(org.mockito.ArgumentMatchers.any(ProjectTask.class));
    }

    @Test
    void adminCannotChangeTaskWorkflowStatus() {
        UUID taskId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        Project project = mock(Project.class);
        ProjectTask task = mock(ProjectTask.class);
        when(currentUser.require()).thenReturn(admin);
        when(tasks.findByIdAndArchivedAtIsNull(taskId)).thenReturn(Optional.of(task));
        when(task.getProject()).thenReturn(project);
        when(project.getArchivedAt()).thenReturn(null);
        when(project.getWorkspaceStatus()).thenReturn(WorkspaceProjectStatus.ACTIVE);

        DomainException error = assertThrows(DomainException.class, () -> taskService.changeWorkflowStatus(
                taskId, new TaskWorkflowStatusRequest(TaskWorkflowStatus.IN_PROGRESS)
        ));

        assertEquals(403, error.getStatus().value());
        verify(histories, never()).save(org.mockito.ArgumentMatchers.any(TaskHistory.class));
    }

    @Test
    void developerCannotReadAnotherDevelopersTask() {
        UUID taskId = UUID.randomUUID();
        User actor = mock(User.class);
        User assignee = mock(User.class);
        Project project = mock(Project.class);
        ProjectTask task = mock(ProjectTask.class);
        when(actor.getRole()).thenReturn(Role.DEVELOPER);
        when(actor.getId()).thenReturn(UUID.randomUUID());
        when(assignee.getId()).thenReturn(UUID.randomUUID());
        when(currentUser.require()).thenReturn(actor);
        when(tasks.findByIdAndArchivedAtIsNull(taskId)).thenReturn(Optional.of(task));
        when(task.getProject()).thenReturn(project);
        when(project.getArchivedAt()).thenReturn(null);
        when(task.getAssignee()).thenReturn(assignee);

        DomainException error = assertThrows(DomainException.class, () -> taskService.get(taskId));

        assertEquals(403, error.getStatus().value());
    }

    @Test
    void projectManagerCannotCreateTasksBeforeAcceptingProjectAssignment() {
        UUID projectId = UUID.randomUUID();
        User manager = mock(User.class);
        Project project = mock(Project.class);
        when(manager.getRole()).thenReturn(Role.PROJECT_MANAGER);
        when(manager.getId()).thenReturn(UUID.randomUUID());
        when(currentUser.require()).thenReturn(manager);
        when(projects.findByIdAndArchivedAtIsNull(projectId)).thenReturn(Optional.of(project));
        when(project.getManager()).thenReturn(manager);
        when(project.isAcknowledged()).thenReturn(false);

        DomainException error = assertThrows(DomainException.class, () -> taskService.create(new TaskRequest(
                projectId, "Task", "Description", UUID.randomUUID(), Priority.MEDIUM,
                LocalDate.now().plusDays(1), null, 3
        )));

        assertEquals(403, error.getStatus().value());
        verify(tasks, never()).save(org.mockito.ArgumentMatchers.any(ProjectTask.class));
    }

    @Test
    void projectManagerCannotCreateTasksInAnotherManagersProject() {
        UUID projectId = UUID.randomUUID();
        User actor = mock(User.class);
        User owner = mock(User.class);
        Project project = mock(Project.class);
        when(actor.getRole()).thenReturn(Role.PROJECT_MANAGER);
        when(actor.getId()).thenReturn(UUID.randomUUID());
        when(owner.getId()).thenReturn(UUID.randomUUID());
        when(currentUser.require()).thenReturn(actor);
        when(projects.findByIdAndArchivedAtIsNull(projectId)).thenReturn(Optional.of(project));
        when(project.getManager()).thenReturn(owner);

        DomainException error = assertThrows(DomainException.class, () -> taskService.create(new TaskRequest(
                projectId, "Task", "Description", UUID.randomUUID(), Priority.MEDIUM,
                LocalDate.now().plusDays(1), null, 3
        )));

        assertEquals(403, error.getStatus().value());
        verify(tasks, never()).save(org.mockito.ArgumentMatchers.any(ProjectTask.class));
    }

    private static User user(Role role) {
        return new User("Test User", role.name().toLowerCase() + "@example.test", "hash", role,
                AccountStatus.APPROVED);
    }
}
