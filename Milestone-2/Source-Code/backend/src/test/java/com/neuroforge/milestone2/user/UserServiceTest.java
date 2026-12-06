package com.neuroforge.milestone2.user;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.project.ProjectAssignmentRepository;
import com.neuroforge.milestone2.project.ProjectMemberRepository;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.task.TaskRepository;
import com.neuroforge.milestone2.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock private UserRepository users;
    @Mock private UserApprovalRepository approvals;
    @Mock private ProjectAssignmentRepository assignments;
    @Mock private ProjectMemberRepository members;
    @Mock private TaskRepository tasks;
    @Mock private CurrentUser currentUser;
    @InjectMocks private UserService service;

    @Test
    void adminCanApprovePendingUserAndRecordDecision() {
        User admin = new User("Admin", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        User pending = new User("Developer", "dev@example.test", "hash", Role.DEVELOPER, AccountStatus.PENDING);
        UUID userId = UUID.randomUUID();
        when(currentUser.require()).thenReturn(admin);
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(pending));

        var response = service.updateStatus(userId, AccountStatus.APPROVED, "Approved");

        assertEquals("APPROVED", response.accountStatus());
        org.mockito.ArgumentCaptor<UserApproval> approvalCaptor =
                org.mockito.ArgumentCaptor.forClass(UserApproval.class);
        verify(approvals).save(approvalCaptor.capture());
        assertEquals(ApprovalDecision.APPROVED, approvalCaptor.getValue().getDecision());
    }

    @Test
    void pendingIsNotAnApprovalDecision() {
        User admin = new User("Admin", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(admin);

        assertThrows(DomainException.class,
                () -> service.updateStatus(UUID.randomUUID(), AccountStatus.PENDING, null));

        verify(users, never()).findByIdForUpdate(any());
        verify(approvals, never()).save(any(UserApproval.class));
    }

    @Test
    void nonAdminCannotReviewAccounts() {
        when(currentUser.require()).thenReturn(
                new User("Manager", "manager@example.test", "hash", Role.PROJECT_MANAGER, AccountStatus.APPROVED));

        assertThrows(DomainException.class, () ->
                service.updateStatus(UUID.randomUUID(), AccountStatus.APPROVED, null));
    }

    @Test
    void adminCannotGrantAdminRoleThroughRoleManagement() {
        when(currentUser.require()).thenReturn(
                new User("Admin", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED));

        assertThrows(DomainException.class, () ->
                service.updateRole(UUID.randomUUID(), Role.ADMIN));
    }

    @Test
    void bootstrapAdminCannotBeDemotedThroughRoleManagement() {
        UUID userId = UUID.randomUUID();
        User bootstrapAdmin = new User("Admin", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(bootstrapAdmin);
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(bootstrapAdmin));

        DomainException exception = assertThrows(DomainException.class,
                () -> service.updateRole(userId, Role.TESTER));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void cannotChangeProjectManagerRoleWhileProjectsRemainAssigned() {
        UUID userId = UUID.randomUUID();
        User manager = new User("Manager", "manager@example.test", "hash", Role.PROJECT_MANAGER, AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(
                new User("Admin", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(manager));
        when(assignments.existsByManager_IdAndProject_ArchivedAtIsNull(userId)).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.updateRole(userId, Role.TESTER));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void cannotChangeDeveloperRoleWhileMembershipOrUnfinishedAssignmentsRemain() {
        UUID userId = UUID.randomUUID();
        User developer = new User("Developer", "dev@example.test", "hash", Role.DEVELOPER, AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(
                new User("Admin", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(developer));
        when(members.existsByUser_IdAndProject_ArchivedAtIsNull(userId)).thenReturn(false);
        when(tasks.existsByAssignee_IdAndArchivedAtIsNullAndProject_ArchivedAtIsNullAndStatusNot(
                userId, TaskStatus.DONE)).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.updateRole(userId, Role.PROJECT_MANAGER));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void cannotChangeDeveloperRoleWhileProjectMembershipRemains() {
        UUID userId = UUID.randomUUID();
        User developer = new User("Developer", "dev@example.test", "hash", Role.DEVELOPER, AccountStatus.APPROVED);
        when(currentUser.require()).thenReturn(
                new User("Admin", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(developer));
        when(members.existsByUser_IdAndProject_ArchivedAtIsNull(userId)).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.updateRole(userId, Role.TESTER));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT, exception.getStatus());
    }
}
