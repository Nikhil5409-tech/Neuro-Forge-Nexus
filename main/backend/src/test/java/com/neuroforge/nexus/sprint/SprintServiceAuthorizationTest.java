package com.neuroforge.nexus.sprint;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.SprintCreateRequest;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.project.ProjectMemberRepository;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.task.ProjectTaskRepository;
import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintServiceAuthorizationTest {
    @Mock private SprintRepository sprints;
    @Mock private SprintTaskRepository sprintTasks;
    @Mock private ProjectRepository projects;
    @Mock private ProjectTaskRepository tasks;
    @Mock private ProjectMemberRepository members;
    @Mock private NotificationRepository notifications;
    @Mock private CurrentUser currentUser;
    @Mock private SprintProgressCalculator progressCalculator;

    @InjectMocks
    private SprintService sprintService;

    @Test
    void adminCannotCreateSprints() {
        UUID projectId = UUID.randomUUID();
        Project project = mock(Project.class);
        when(currentUser.require()).thenReturn(new User("Administrator", "admin@example.test", "hash",
                Role.ADMIN, AccountStatus.APPROVED));
        when(projects.findByIdAndArchivedAtIsNull(projectId)).thenReturn(Optional.of(project));
        when(project.getArchivedAt()).thenReturn(null);

        DomainException error = assertThrows(DomainException.class, () -> sprintService.create(new SprintCreateRequest(
                projectId, "Sprint", "Goal", null, LocalDate.now(), LocalDate.now().plusDays(7)
        )));

        assertEquals(403, error.getStatus().value());
        verify(sprints, never()).save(org.mockito.ArgumentMatchers.any(Sprint.class));
    }

    @Test
    void projectManagerCannotCreateSprintsInAnotherManagersProject() {
        UUID projectId = UUID.randomUUID();
        User actor = mock(User.class);
        User owner = mock(User.class);
        Project project = mock(Project.class);
        when(actor.getRole()).thenReturn(Role.PROJECT_MANAGER);
        when(actor.getId()).thenReturn(UUID.randomUUID());
        when(owner.getId()).thenReturn(UUID.randomUUID());
        when(currentUser.require()).thenReturn(actor);
        when(projects.findByIdAndArchivedAtIsNull(projectId)).thenReturn(Optional.of(project));
        when(project.getArchivedAt()).thenReturn(null);
        when(project.getManager()).thenReturn(owner);

        DomainException error = assertThrows(DomainException.class, () -> sprintService.create(new SprintCreateRequest(
                projectId, "Sprint", "Goal", null, LocalDate.now(), LocalDate.now().plusDays(7)
        )));

        assertEquals(403, error.getStatus().value());
        verify(sprints, never()).save(org.mockito.ArgumentMatchers.any(Sprint.class));
    }
}
