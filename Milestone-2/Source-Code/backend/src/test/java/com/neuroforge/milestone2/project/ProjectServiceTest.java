package com.neuroforge.milestone2.project;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.project.dto.ProjectResponse;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.sprint.SprintRepository;
import com.neuroforge.milestone2.sprint.SprintStatus;
import com.neuroforge.milestone2.task.TaskRepository;
import com.neuroforge.milestone2.task.TaskStatus;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import com.neuroforge.milestone2.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {
    @Mock private ProjectRepository projects;
    @Mock private ProjectAssignmentRepository assignments;
    @Mock private ProjectMemberRepository members;
    @Mock private ProjectAssignmentHistoryRepository assignmentHistory;
    @Mock private TaskRepository tasks;
    @Mock private UserRepository users;
    @Mock private CurrentUser currentUser;
    @Mock private SprintRepository sprints;
    @InjectMocks private ProjectService service;

    @Test
    void managerCannotReadAnotherManagersProject() {
        UUID projectId = UUID.randomUUID();
        UUID managerId = UUID.randomUUID();
        UUID otherManagerId = UUID.randomUUID();
        User manager = new User("Manager One", "one@example.test", "hash", Role.PROJECT_MANAGER, AccountStatus.APPROVED);
        User otherManager = new User("Manager Two", "two@example.test", "hash", Role.PROJECT_MANAGER, AccountStatus.APPROVED);
        ReflectionTestUtils.setField(manager, "id", managerId);
        ReflectionTestUtils.setField(otherManager, "id", otherManagerId);
        Project project = new Project("Project", "Description", java.time.LocalDate.now(),
                java.time.LocalDate.now().plusDays(1), otherManager);
        ReflectionTestUtils.setField(project, "id", projectId);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(projects.findByIdAndArchivedAtIsNull(projectId)).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(projectId))
                .thenReturn(Optional.of(new ProjectAssignment(project, otherManager, otherManager)));

        DomainException exception = assertThrows(DomainException.class, () -> service.get(projectId));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
    }

    @Test
    void acceptedProjectManagerCanAdvanceProjectStatus() {
        UUID projectId = UUID.randomUUID();
        User manager = user(Role.PROJECT_MANAGER);
        Project project = project(projectId, manager);
        ProjectAssignment assignment = new ProjectAssignment(project, manager, manager);
        assignment.respond(ProjectAssignment.ResponseStatus.ACCEPTED);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(projectId)).thenReturn(Optional.of(assignment));

        ProjectResponse response = service.updateStatus(projectId, ProjectStatus.ACTIVE);

        assertEquals(ProjectStatus.ACTIVE.name(), response.status());
    }

    @Test
    void managerCannotChangeStatusOfAnotherManagersProject() {
        UUID projectId = UUID.randomUUID();
        User manager = user(Role.PROJECT_MANAGER);
        User otherManager = user(Role.PROJECT_MANAGER);
        Project project = project(projectId, otherManager);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(projectId)).thenReturn(Optional.of(
                new ProjectAssignment(project, otherManager, otherManager)));

        DomainException exception = assertThrows(DomainException.class,
                () -> service.updateStatus(projectId, ProjectStatus.ACTIVE));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verify(tasks, never()).existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, TaskStatus.DONE);
    }

    @Test
    void projectCannotBeCompletedWhileTasksRemainUnfinished() {
        UUID projectId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        Project project = project(projectId, admin);
        project.changeStatus(ProjectStatus.ACTIVE);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));
        when(tasks.existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, TaskStatus.DONE)).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.updateStatus(projectId, ProjectStatus.COMPLETED));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        assertEquals(ProjectStatus.ACTIVE, project.getStatus());
    }

    @Test
    void projectCannotBeCompletedWhileSprintIsPlannedOrActive() {
        UUID projectId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        Project project = project(projectId, admin);
        project.changeStatus(ProjectStatus.ACTIVE);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));
        when(sprints.existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, SprintStatus.COMPLETED))
                .thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.updateStatus(projectId, ProjectStatus.COMPLETED));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        assertEquals(ProjectStatus.ACTIVE, project.getStatus());
    }

    @Test
    void invalidProjectStatusTransitionIsRejected() {
        UUID projectId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        Project project = project(projectId, admin);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));

        DomainException exception = assertThrows(DomainException.class,
                () -> service.updateStatus(projectId, ProjectStatus.COMPLETED));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(tasks, never()).existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, TaskStatus.DONE);
    }

    @Test
    void projectCannotBeArchivedBeforeCompletion() {
        UUID projectId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        Project project = project(projectId, admin);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));

        DomainException exception = assertThrows(DomainException.class, () -> service.delete(projectId));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(tasks, never()).existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, TaskStatus.DONE);
    }

    @Test
    void projectArchivePreservesEntityInsteadOfDeletingIt() {
        UUID projectId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        Project project = project(projectId, admin);
        project.changeStatus(ProjectStatus.COMPLETED);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));

        service.delete(projectId);

        org.junit.jupiter.api.Assertions.assertNotNull(project.getArchivedAt());
        verify(projects, never()).delete(project);
    }

    @Test
    void projectArchiveIsBlockedWhileUnfinishedTasksRemain() {
        UUID projectId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        Project project = project(projectId, admin);
        project.changeStatus(ProjectStatus.COMPLETED);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));
        when(tasks.existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, TaskStatus.DONE)).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class, () -> service.delete(projectId));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        org.junit.jupiter.api.Assertions.assertNull(project.getArchivedAt());
    }

    @Test
    void membershipRemovalIsBlockedWhileDeveloperHasAssignedTask() {
        UUID projectId = UUID.randomUUID();
        UUID developerId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        Project project = project(projectId, admin);
        User developer = user(Role.DEVELOPER);
        ReflectionTestUtils.setField(developer, "id", developerId);
        ProjectMember member = new ProjectMember(project, developer, admin);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));
        when(members.findByProject_IdAndUser_Id(projectId, developerId)).thenReturn(Optional.of(member));
        when(tasks.existsByProject_IdAndAssignee_IdAndArchivedAtIsNull(projectId, developerId)).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.removeMember(projectId, developerId));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(members, never()).delete(member);
    }

    @Test
    void administratorCanTransferProjectManagerWithHistory() {
        UUID projectId = UUID.randomUUID();
        User admin = user(Role.ADMIN);
        User previousManager = user(Role.PROJECT_MANAGER);
        User nextManager = user(Role.PROJECT_MANAGER);
        Project project = project(projectId, admin);
        ProjectAssignment assignment = new ProjectAssignment(project, previousManager, admin);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(projectId)).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(projectId)).thenReturn(Optional.of(assignment));
        when(users.findByIdForUpdate(nextManager.getId())).thenReturn(Optional.of(nextManager));
        when(users.findByIdForUpdate(previousManager.getId())).thenReturn(Optional.of(previousManager));

        service.reassignManager(projectId, nextManager.getId());

        assertEquals(nextManager.getId(), assignment.getManager().getId());
        assertEquals(ProjectAssignment.ResponseStatus.ASSIGNED, assignment.getResponseStatus());
        verify(assignmentHistory).save(org.mockito.ArgumentMatchers.any(ProjectAssignmentHistory.class));
    }

    @Test
    void projectManagerCannotTransferProjectManagerAssignment() {
        when(currentUser.requireApproved()).thenReturn(user(Role.PROJECT_MANAGER));

        DomainException exception = assertThrows(DomainException.class,
                () -> service.reassignManager(UUID.randomUUID(), UUID.randomUUID()));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verify(projects, never()).findActiveByIdForUpdate(org.mockito.ArgumentMatchers.any());
    }

    private Project project(UUID projectId, User creator) {
        Project project = new Project("Project", "Description", java.time.LocalDate.now(),
                java.time.LocalDate.now().plusDays(1), creator);
        ReflectionTestUtils.setField(project, "id", projectId);
        return project;
    }

    private User user(Role role) {
        User user = new User("Test User", UUID.randomUUID() + "@example.test", "hash", role, AccountStatus.APPROVED);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
