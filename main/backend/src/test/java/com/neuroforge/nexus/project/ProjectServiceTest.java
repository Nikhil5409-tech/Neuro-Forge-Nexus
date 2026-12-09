package com.neuroforge.nexus.project;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.sprint.SprintRepository;
import com.neuroforge.nexus.sprint.SprintStatus;
import com.neuroforge.nexus.task.ProjectTaskRepository;
import com.neuroforge.nexus.task.TaskWorkflowStatus;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {
    @Mock
    private ProjectRepository projects;
    @Mock
    private ProjectTaskRepository tasks;
    @Mock
    private UserRepository users;
    @Mock
    private NotificationRepository notifications;
    @Mock
    private ProjectMemberRepository members;
    @Mock
    private ProjectDevOpsAssignmentRepository devopsAssignments;
    @Mock
    private ProjectTesterAssignmentRepository testerAssignments;
    @Mock
    private ProjectAssignmentHistoryRepository assignmentHistory;
    @Mock
    private SprintRepository sprints;
    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private ProjectService projectService;

    @Test
    void onlyAdminsCanAssignDevOpsEngineersToProjects() {
        User manager = new User("Manager", "manager@example.test", "hash", Role.PROJECT_MANAGER,
                AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(manager);

        assertThrows(DomainException.class,
                () -> projectService.assignDevOpsEngineer(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void onlyAdminsCanAssignTestersToProjects() {
        User manager = new User("Manager", "manager@example.test", "hash", Role.PROJECT_MANAGER,
                AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(manager);

        assertThrows(DomainException.class,
                () -> projectService.assignTester(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void preventsCompletionWhileAnyActiveTaskIsUnfinished() {
        UUID projectId = UUID.randomUUID();
        User manager = new User("Manager", "manager@example.test", "hash", Role.PROJECT_MANAGER,
                AccountStatus.APPROVED);
        User admin = new User("Administrator", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        Project project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(1),
                null, manager, admin);
        project.changeWorkspaceStatus(WorkspaceProjectStatus.ACTIVE);
        when(currentUser.require()).thenReturn(admin);
        when(projects.findByIdAndArchivedAtIsNull(projectId)).thenReturn(Optional.of(project));
        when(tasks.existsByProjectIdAndArchivedAtIsNullAndWorkflowStatusNot(projectId, TaskWorkflowStatus.DONE))
                .thenReturn(true);

        assertThrows(DomainException.class,
                () -> projectService.updateWorkspaceStatus(projectId, WorkspaceProjectStatus.COMPLETED));

        assertEquals(WorkspaceProjectStatus.ACTIVE, project.getWorkspaceStatus());
    }

    @Test
    void preventsCompletionWhileAnyActiveSprintIsUnfinished() {
        UUID projectId = UUID.randomUUID();
        User manager = new User("Manager", "manager@example.test", "hash", Role.PROJECT_MANAGER,
                AccountStatus.APPROVED);
        User admin = new User("Administrator", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        Project project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(1),
                null, manager, admin);
        project.changeWorkspaceStatus(WorkspaceProjectStatus.ACTIVE);
        when(currentUser.require()).thenReturn(admin);
        when(projects.findByIdAndArchivedAtIsNull(projectId)).thenReturn(Optional.of(project));
        when(tasks.existsByProjectIdAndArchivedAtIsNullAndWorkflowStatusNot(projectId, TaskWorkflowStatus.DONE))
                .thenReturn(false);
        when(sprints.existsByProject_IdAndStatusNotAndArchivedAtIsNull(projectId, SprintStatus.COMPLETED))
                .thenReturn(true);

        assertThrows(DomainException.class,
                () -> projectService.updateWorkspaceStatus(projectId, WorkspaceProjectStatus.COMPLETED));

        assertEquals(WorkspaceProjectStatus.ACTIVE, project.getWorkspaceStatus());
    }
}
