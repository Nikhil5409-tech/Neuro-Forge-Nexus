package com.neuroforge.nexus.user;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.project.ProjectMemberRepository;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.task.ProjectTaskRepository;
import com.neuroforge.nexus.task.TaskWorkflowStatus;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock
    private UserRepository users;

    @Mock
    private NotificationRepository notifications;

    @Mock
    private CurrentUser currentUser;

    @Mock
    private ProjectRepository projects;

    @Mock
    private ProjectMemberRepository projectMembers;

    @Mock
    private ProjectTaskRepository tasks;

    @InjectMocks
    private AdminService adminService;

    @Test
    void suspendsAnApprovedNonAdminAccount() {
        UUID userId = UUID.randomUUID();
        User user = new User("Former teammate", "former@example.test", "hash", Role.DEVELOPER, AccountStatus.APPROVED);
        when(users.findById(userId)).thenReturn(Optional.of(user));

        var response = adminService.review(userId, AccountStatus.SUSPENDED);

        assertEquals(AccountStatus.SUSPENDED, user.getStatus());
        assertEquals("SUSPENDED", response.status());
        verifyNoInteractions(notifications, currentUser);
    }

    @Test
    void doesNotAllowSuspendingPendingAccounts() {
        UUID userId = UUID.randomUUID();
        User user = new User("New teammate", "new@example.test", "hash", Role.DEVELOPER, AccountStatus.PENDING);
        when(users.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(DomainException.class, () -> adminService.review(userId, AccountStatus.SUSPENDED));

        assertEquals(AccountStatus.PENDING, user.getStatus());
        verifyNoInteractions(notifications, currentUser);
    }

    @Test
    void updatesRoleWhenTheUserHasNoActiveWork() {
        UUID userId = UUID.randomUUID();
        User actor = new User("Administrator", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        User user = new User("Former developer", "former@example.test", "hash", Role.DEVELOPER, AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(actor);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(projects.existsByManager_IdAndArchivedAtIsNullAndWorkspaceStatusNot(
                userId, com.neuroforge.nexus.project.WorkspaceProjectStatus.COMPLETED)).thenReturn(false);
        when(projectMembers.existsByUser_IdAndProject_ArchivedAtIsNullAndProject_WorkspaceStatusNot(
                userId, com.neuroforge.nexus.project.WorkspaceProjectStatus.COMPLETED)).thenReturn(false);
        when(tasks.existsByAssignee_IdAndArchivedAtIsNullAndProject_ArchivedAtIsNullAndWorkflowStatusNot(
                userId, TaskWorkflowStatus.DONE)).thenReturn(false);

        var response = adminService.updateRole(userId, Role.TESTER);

        assertEquals(Role.TESTER, user.getRole());
        assertEquals("TESTER", response.role());
        verify(notifications).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void blocksRoleChangesWhileTheUserManagesAnActiveProject() {
        UUID userId = UUID.randomUUID();
        User actor = new User("Administrator", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        User user = new User("Project manager", "manager@example.test", "hash", Role.PROJECT_MANAGER,
                AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(actor);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(projects.existsByManager_IdAndArchivedAtIsNullAndWorkspaceStatusNot(
                userId, com.neuroforge.nexus.project.WorkspaceProjectStatus.COMPLETED)).thenReturn(true);

        assertThrows(DomainException.class, () -> adminService.updateRole(userId, Role.TESTER));

        assertEquals(Role.PROJECT_MANAGER, user.getRole());
    }
}
