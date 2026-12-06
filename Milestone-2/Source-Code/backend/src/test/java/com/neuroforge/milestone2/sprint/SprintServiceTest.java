package com.neuroforge.milestone2.sprint;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.notification.NotificationService;
import com.neuroforge.milestone2.project.Project;
import com.neuroforge.milestone2.project.ProjectAssignment;
import com.neuroforge.milestone2.project.ProjectAssignmentRepository;
import com.neuroforge.milestone2.project.ProjectMemberRepository;
import com.neuroforge.milestone2.project.ProjectMember;
import com.neuroforge.milestone2.project.ProjectRepository;
import com.neuroforge.milestone2.project.ProjectStatus;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.sprint.dto.CreateSprintRequest;
import com.neuroforge.milestone2.sprint.dto.SprintProgressResponse;
import com.neuroforge.milestone2.task.Task;
import com.neuroforge.milestone2.task.TaskPriority;
import com.neuroforge.milestone2.task.TaskRepository;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintServiceTest {
    @Mock private SprintRepository sprints;
    @Mock private SprintTaskRepository sprintTasks;
    @Mock private ProjectRepository projects;
    @Mock private TaskRepository tasks;
    @Mock private ProjectAssignmentRepository assignments;
    @Mock private ProjectMemberRepository members;
    @Mock private CurrentUser currentUser;
    @Mock private NotificationService notifications;
    @Mock private SprintProgressCalculator progressCalculator;
    @InjectMocks private SprintService service;

    private User admin;
    private User manager;
    private Project project;
    private Sprint sprint;

    @BeforeEach
    void setUp() {
        admin = user(Role.ADMIN);
        manager = user(Role.PROJECT_MANAGER);
        project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(30), admin);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        sprint = new Sprint("Sprint", "Goal", "Description", project,
                LocalDate.now(), LocalDate.now().plusDays(7));
        ReflectionTestUtils.setField(sprint, "id", UUID.randomUUID());
    }

    @Test
    void createStoresSprintAndNotifiesOtherProjectMembers() {
        User developer = user(Role.DEVELOPER);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(sprints.save(any(Sprint.class))).thenAnswer(invocation -> {
            Sprint saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", sprint.getId());
            return saved;
        });
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                new ProjectAssignment(project, manager, admin)));
        when(members.findByProject_Id(project.getId())).thenReturn(List.of(
                new ProjectMember(project, developer, admin)));
        when(progressCalculator.calculate(anyCollection())).thenReturn(Map.of(
                sprint.getId(), progress(sprint, 0, 0)));

        var response = service.create(new CreateSprintRequest(project.getId(), "Release sprint",
                "Ship the release", null, LocalDate.now(), LocalDate.now().plusDays(7)));

        assertEquals("Release sprint", response.name());
        assertEquals(SprintStatus.PLANNED, response.status());
        assertEquals("0.00", response.completionPercentage().toPlainString());
        verify(sprints).save(any(Sprint.class));
        verify(notifications).createSprint(eq(manager), eq(admin), any(Sprint.class), eq("SPRINT_CREATED"),
                eq("Sprint created"), eq("Test User created sprint: Release sprint"));
        verify(notifications).createSprint(eq(developer), eq(admin), any(Sprint.class), eq("SPRINT_CREATED"),
                eq("Sprint created"), eq("Test User created sprint: Release sprint"));
    }

    @Test
    void createRejectsReversedDatesBeforeDatabaseAccess() {
        when(currentUser.requireApproved()).thenReturn(admin);

        DomainException exception = assertThrows(DomainException.class, () -> service.create(
                new CreateSprintRequest(project.getId(), "Sprint", null, null,
                        LocalDate.now().plusDays(2), LocalDate.now())));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(projects, never()).findActiveByIdForUpdate(any());
    }

    @Test
    void managerCannotManageAnotherManagersSprint() {
        ProjectAssignment assignment = new ProjectAssignment(project, user(Role.PROJECT_MANAGER), admin);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(sprints.findByIdAndArchivedAtIsNull(sprint.getId())).thenReturn(Optional.of(sprint));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(sprints.findActiveByIdForUpdate(sprint.getId())).thenReturn(Optional.of(sprint));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(assignment));

        DomainException exception = assertThrows(DomainException.class, () -> service.changeStatus(
                sprint.getId(), SprintStatus.ACTIVE));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        assertEquals(SprintStatus.PLANNED, sprint.getStatus());
    }

    @Test
    void projectManagerMustAcceptProjectAssignmentBeforeManagingSprint() {
        ProjectAssignment assignment = new ProjectAssignment(project, manager, admin);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(sprints.findByIdAndArchivedAtIsNull(sprint.getId())).thenReturn(Optional.of(sprint));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(sprints.findActiveByIdForUpdate(sprint.getId())).thenReturn(Optional.of(sprint));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(assignment));

        DomainException exception = assertThrows(DomainException.class, () -> service.changeStatus(
                sprint.getId(), SprintStatus.ACTIVE));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
    }

    @Test
    void sprintCannotCompleteWhileTasksRemain() {
        sprint.changeStatus(SprintStatus.ACTIVE);
        stubSprintForAdmin();
        when(progressCalculator.calculate(List.of(sprint))).thenReturn(Map.of(
                sprint.getId(), progress(sprint, 2, 1)));

        DomainException exception = assertThrows(DomainException.class, () -> service.changeStatus(
                sprint.getId(), SprintStatus.COMPLETED));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        assertEquals(SprintStatus.ACTIVE, sprint.getStatus());
        verify(notifications, never()).createSprint(any(), any(), any(), any(), any(), any());
    }

    @Test
    void completedSprintRejectsFurtherStatusChanges() {
        stubSprintForAdmin();

        DomainException exception = assertThrows(DomainException.class, () -> service.changeStatus(
                sprint.getId(), SprintStatus.COMPLETED));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(progressCalculator, never()).calculate(anyCollection());
    }

    @Test
    void plannedSprintCanBeActivated() {
        stubSprintForAdmin();
        User developer = user(Role.DEVELOPER);
        ProjectAssignment assignment = new ProjectAssignment(project, manager, admin);
        assignment.respond(ProjectAssignment.ResponseStatus.ACCEPTED);
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(assignment));
        when(members.findByProject_Id(project.getId())).thenReturn(List.of(
                new ProjectMember(project, developer, admin),
                new ProjectMember(project, developer, admin)));
        when(progressCalculator.calculate(List.of(sprint))).thenReturn(Map.of(
                sprint.getId(), progress(sprint, 0, 0)));

        var response = service.changeStatus(sprint.getId(), SprintStatus.ACTIVE);

        assertEquals(SprintStatus.ACTIVE, response.status());
        verify(notifications, times(1)).createSprint(manager, admin, sprint, "SPRINT_ACTIVATED",
                "Sprint activated", "Test User activated sprint: Sprint");
        verify(notifications, times(1)).createSprint(developer, admin, sprint, "SPRINT_ACTIVATED",
                "Sprint activated", "Test User activated sprint: Sprint");
        verify(notifications, never()).createSprint(org.mockito.ArgumentMatchers.eq(admin), any(), any(),
                any(), any(), any());
    }

    @Test
    void successfulCompletionNotifiesOtherApprovedProjectManager() {
        sprint.changeStatus(SprintStatus.ACTIVE);
        ProjectAssignment assignment = new ProjectAssignment(project, manager, admin);
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(assignment));
        when(currentUser.requireApproved()).thenReturn(admin);
        when(sprints.findByIdAndArchivedAtIsNull(sprint.getId())).thenReturn(Optional.of(sprint));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(sprints.findActiveByIdForUpdate(sprint.getId())).thenReturn(Optional.of(sprint));
        when(progressCalculator.calculate(List.of(sprint))).thenReturn(Map.of(
                sprint.getId(), progress(sprint, 2, 2)));
        when(members.findByProject_Id(project.getId())).thenReturn(List.of());

        var response = service.changeStatus(sprint.getId(), SprintStatus.COMPLETED);

        assertEquals(SprintStatus.COMPLETED, response.status());
        verify(notifications).createSprint(manager, admin, sprint, "SPRINT_COMPLETED",
                "Sprint completed", "Test User completed sprint: Sprint");
    }

    @Test
    void taskFromAnotherProjectCannotBeAddedToSprint() {
        stubSprintForAdmin();
        Project otherProject = new Project("Other", "Description", LocalDate.now(),
                LocalDate.now().plusDays(10), admin);
        ReflectionTestUtils.setField(otherProject, "id", UUID.randomUUID());
        Task task = task(otherProject);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));

        DomainException exception = assertThrows(DomainException.class, () -> service.addTask(
                sprint.getId(), task.getId()));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(sprintTasks, never()).save(any(SprintTask.class));
    }

    @Test
    void duplicateTaskAssociationIsRejected() {
        stubSprintForAdmin();
        Task task = task(project);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(sprintTasks.existsBySprint_IdAndTask_Id(sprint.getId(), task.getId())).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class, () -> service.addTask(
                sprint.getId(), task.getId()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(sprintTasks, never()).save(any(SprintTask.class));
    }

    @Test
    void taskCannotBelongToMoreThanOneNonArchivedSprint() {
        stubSprintForAdmin();
        Task task = task(project);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(sprintTasks.existsByTask_Id(task.getId())).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class, () -> service.addTask(
                sprint.getId(), task.getId()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(sprintTasks, never()).save(any(SprintTask.class));
    }

    @Test
    void developerSprintTaskViewOnlyQueriesTasksAssignedToThem() {
        User developer = user(Role.DEVELOPER);
        Task assigned = task(project, developer);
        SprintTask association = new SprintTask(sprint, assigned);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(sprints.findByIdAndArchivedAtIsNull(sprint.getId())).thenReturn(Optional.of(sprint));
        when(projects.findByIdAndArchivedAtIsNull(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(true);
        when(sprintTasks.findBySprint_IdAndTask_Assignee_Id(
                sprint.getId(), developer.getId(), PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(association)));

        var page = service.tasks(sprint.getId(), PageRequest.of(0, 20));

        assertEquals(1, page.getTotalElements());
        assertEquals(assigned.getId(), page.getContent().get(0).id());
        verify(sprintTasks).findBySprint_IdAndTask_Assignee_Id(
                sprint.getId(), developer.getId(), PageRequest.of(0, 20));
        verify(sprintTasks, never()).findBySprint_Id(sprint.getId(), PageRequest.of(0, 20));
    }

    @Test
    void developerCannotReadSprintForAnotherProject() {
        User developer = user(Role.DEVELOPER);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(sprints.findByIdAndArchivedAtIsNull(sprint.getId())).thenReturn(Optional.of(sprint));
        when(projects.findByIdAndArchivedAtIsNull(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(false);

        DomainException exception = assertThrows(DomainException.class, () -> service.get(sprint.getId()));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verify(progressCalculator, never()).calculate(anyCollection());
    }

    @Test
    void archivingSprintRemovesLinksButPreservesSprintAndTasks() {
        stubSprintForAdmin();

        service.archive(sprint.getId());

        assertNotNull(sprint.getArchivedAt());
        verify(sprintTasks).deleteBySprint_Id(sprint.getId());
        verify(sprints, never()).delete(sprint);
        verify(tasks, never()).delete(any(Task.class));
    }

    private void stubSprintForAdmin() {
        when(currentUser.requireApproved()).thenReturn(admin);
        when(sprints.findByIdAndArchivedAtIsNull(sprint.getId())).thenReturn(Optional.of(sprint));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(sprints.findActiveByIdForUpdate(sprint.getId())).thenReturn(Optional.of(sprint));
    }

    private SprintProgressResponse progress(Sprint selected, long total, long completed) {
        BigDecimal percentage = total == 0 ? new BigDecimal("0.00")
                : BigDecimal.valueOf(completed * 100.0 / total).setScale(2, java.math.RoundingMode.HALF_UP);
        return new SprintProgressResponse(selected.getId(), total, completed, total - completed, percentage);
    }

    private Task task(Project taskProject) {
        return task(taskProject, user(Role.DEVELOPER));
    }

    private Task task(Project taskProject, User assignee) {
        Task task = new Task("Task", "Details", taskProject, assignee, admin, TaskPriority.MEDIUM,
                LocalDate.now(), LocalDate.now().plusDays(2));
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());
        return task;
    }

    private User user(Role role) {
        User user = new User("Test User", UUID.randomUUID() + "@example.test", "hash", role, AccountStatus.APPROVED);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
