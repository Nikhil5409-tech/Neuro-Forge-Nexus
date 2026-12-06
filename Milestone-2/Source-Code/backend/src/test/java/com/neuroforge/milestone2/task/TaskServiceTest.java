package com.neuroforge.milestone2.task;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.notification.NotificationService;
import com.neuroforge.milestone2.project.Project;
import com.neuroforge.milestone2.project.ProjectAssignment;
import com.neuroforge.milestone2.project.ProjectAssignmentRepository;
import com.neuroforge.milestone2.project.ProjectMemberRepository;
import com.neuroforge.milestone2.project.ProjectRepository;
import com.neuroforge.milestone2.project.ProjectStatus;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.sprint.Sprint;
import com.neuroforge.milestone2.sprint.SprintTaskRepository;
import com.neuroforge.milestone2.sprint.SprintTask;
import com.neuroforge.milestone2.sprint.SprintStatus;
import com.neuroforge.milestone2.task.dto.AssignmentResponseRequest;
import com.neuroforge.milestone2.task.dto.CreateTaskRequest;
import com.neuroforge.milestone2.task.dto.ReassignTaskRequest;
import com.neuroforge.milestone2.task.dto.UpdateTaskRequest;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import com.neuroforge.milestone2.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {
    @Mock private TaskRepository tasks;
    @Mock private TaskHistoryRepository histories;
    @Mock private ProjectRepository projects;
    @Mock private ProjectAssignmentRepository assignments;
    @Mock private ProjectMemberRepository members;
    @Mock private UserRepository users;
    @Mock private CurrentUser currentUser;
    @Mock private NotificationService notifications;
    @Mock private SprintTaskRepository sprintTasks;
    @InjectMocks private TaskService service;

    private User manager;
    private User developer;
    private User otherDeveloper;
    private Project project;

    @BeforeEach
    void setUp() {
        manager = user(Role.PROJECT_MANAGER);
        developer = user(Role.DEVELOPER);
        otherDeveloper = user(Role.DEVELOPER);
        project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(30), manager);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
    }

    @Test
    void createStartsWithTodoAndPendingAssignmentAndRecordsAssignment() {
        ProjectAssignment assignment = assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(assignment));
        when(users.findByIdForUpdate(developer.getId())).thenReturn(Optional.of(developer));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(true);
        when(tasks.save(any(Task.class))).thenAnswer(invocation -> {
            Task saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        var response = service.create(createRequest());

        assertEquals(TaskStatus.TO_DO, response.status());
        assertEquals(AssignmentResponseStatus.PENDING, response.assignmentResponseStatus());
        verify(histories, org.mockito.Mockito.times(2)).save(any(TaskHistory.class));
        verify(notifications).create(eq(developer), eq(manager), any(Task.class),
                eq("ASSIGNED"), eq("Task assigned"), any(String.class));
    }

    @Test
    void taskListIncludesAssociatedSprintDetails() {
        User admin = user(Role.ADMIN);
        Task task = newTask(project, developer);
        Sprint sprint = new Sprint(
                "Sprint 1", "Goal", "Description", project,
                LocalDate.now(), LocalDate.now().plusDays(7)
        );
        ReflectionTestUtils.setField(sprint, "id", UUID.randomUUID());
        SprintTask sprintTask = new SprintTask(sprint, task);
        Pageable pageable = PageRequest.of(0, 20);
        when(currentUser.requireApproved()).thenReturn(admin);
        when(tasks.findAll(org.mockito.ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(task), pageable, 1));
        when(sprintTasks.findByTask_IdInAndSprint_ArchivedAtIsNull(List.of(task.getId())))
                .thenReturn(List.of(sprintTask));

        var page = service.list(null, null, null, null, null, null, sprint.getId(), pageable);

        assertEquals(sprint.getId(), page.getContent().get(0).sprintId());
        assertEquals(sprint.getName(), page.getContent().get(0).sprintName());
        verify(sprintTasks).findByTask_IdInAndSprint_ArchivedAtIsNull(List.of(task.getId()));
    }

    @Test
    void projectManagerCannotCreateTaskInAnotherManagersProject() {
        User otherManager = user(Role.PROJECT_MANAGER);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, otherManager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        DomainException exception = assertThrows(DomainException.class, () -> service.create(createRequest()));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verify(tasks, never()).save(any(Task.class));
    }

    @Test
    void cannotCreateTaskForCompletedProject() {
        ReflectionTestUtils.setField(project, "status", ProjectStatus.COMPLETED);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));

        DomainException exception = assertThrows(DomainException.class, () -> service.create(createRequest()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(assignments, never()).findByProject_Id(any());
    }

    @Test
    void developerMustAcceptAssignmentBeforeChangingKanbanStatus() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.changeStatus(task.getId(), TaskStatus.IN_PROGRESS));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        assertEquals(TaskStatus.TO_DO, task.getStatus());
        verify(histories, never()).save(any(TaskHistory.class));
    }

    @Test
    void acceptedDeveloperCanMoveTaskForward() {
        Task task = task(project, developer);
        task.respondToAssignment(AssignmentResponseStatus.ACCEPTED);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(true);
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        var response = service.changeStatus(task.getId(), TaskStatus.IN_PROGRESS);

        assertEquals(TaskStatus.IN_PROGRESS, response.status());
        verify(histories).save(any(TaskHistory.class));
        verify(notifications).create(eq(manager), eq(developer), eq(task),
                eq("STATUS_CHANGED"), eq("Task status updated"), any(String.class));
    }

    @Test
    void developerCannotSkipKanbanStatus() {
        Task task = task(project, developer);
        task.respondToAssignment(AssignmentResponseStatus.ACCEPTED);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.changeStatus(task.getId(), TaskStatus.DONE));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(histories, never()).save(any(TaskHistory.class));
    }

    @Test
    void projectManagerCanReopenCompletedTask() {
        Task task = task(project, developer);
        task.changeStatus(TaskStatus.DONE);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        var response = service.changeStatus(task.getId(), TaskStatus.IN_PROGRESS);

        assertEquals(TaskStatus.IN_PROGRESS, response.status());
        verify(histories).save(any(TaskHistory.class));
    }

    @Test
    void taskStatusCannotChangeAfterItsSprintIsCompleted() {
        Task task = task(project, developer);
        task.respondToAssignment(AssignmentResponseStatus.ACCEPTED);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(true);
        when(sprintTasks.existsByTask_IdAndSprint_Status(task.getId(), SprintStatus.COMPLETED)).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.changeStatus(task.getId(), TaskStatus.IN_PROGRESS));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        assertEquals(TaskStatus.TO_DO, task.getStatus());
        verify(histories, never()).save(any(TaskHistory.class));
    }

    @Test
    void managerStatusChangeNotifiesAssignedDeveloper() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        service.changeStatus(task.getId(), TaskStatus.IN_PROGRESS);

        verify(notifications).create(eq(developer), eq(manager), eq(task),
                eq("STATUS_CHANGED"), eq("Task status updated"), any(String.class));
    }

    @Test
    void developerCannotReadAnotherDevelopersTask() {
        Task task = task(project, otherDeveloper);
        when(currentUser.requireApproved()).thenReturn(developer);

        DomainException exception = assertThrows(DomainException.class, () -> service.get(task.getId()));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
    }

    @Test
    void reassignmentResetsResponseAndNotifiesBothDevelopers() {
        Task task = task(project, developer);
        task.respondToAssignment(AssignmentResponseStatus.ACCEPTED);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));
        when(users.findByIdForUpdate(otherDeveloper.getId())).thenReturn(Optional.of(otherDeveloper));
        when(members.existsByProject_IdAndUser_Id(project.getId(), otherDeveloper.getId())).thenReturn(true);

        var response = service.reassign(task.getId(), new ReassignTaskRequest(otherDeveloper.getId()));

        assertEquals(otherDeveloper.getId(), response.assigneeId());
        assertEquals(AssignmentResponseStatus.PENDING, response.assignmentResponseStatus());
        verify(notifications).create(eq(developer), eq(manager), eq(task),
                eq("REASSIGNED"), eq("Task reassigned"), any(String.class));
        verify(notifications).create(eq(otherDeveloper), eq(manager), eq(task),
                eq("REASSIGNED"), eq("Task reassigned"), any(String.class));
    }

    @Test
    void decliningAssignmentDoesNotChangeKanbanStatus() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(true);
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        var response = service.respondToAssignment(task.getId(), AssignmentResponseRequest.Decision.DECLINED);

        assertEquals(AssignmentResponseStatus.DECLINED, response.assignmentResponseStatus());
        assertEquals(TaskStatus.TO_DO, response.status());
    }

    @Test
    void updateRecordsChangedPriorityAndDates() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        service.update(task.getId(), new UpdateTaskRequest(
                "Updated", "Changed details", TaskPriority.HIGH,
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(5)));

        verify(histories, org.mockito.Mockito.times(3)).save(any(TaskHistory.class));
        verify(notifications).create(eq(developer), eq(manager), eq(task),
                eq("UPDATED"), eq("Task updated"), any(String.class));
    }

    @Test
    void noOpTaskUpdateDoesNotSendNotification() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        service.update(task.getId(), new UpdateTaskRequest(
                task.getTitle(), task.getDescription(), task.getPriority(), task.getStartDate(), task.getDueDate()));

        verify(notifications, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void removedDeveloperCannotReadTask() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(false);

        DomainException exception = assertThrows(DomainException.class, () -> service.get(task.getId()));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
    }

    @Test
    void removedDeveloperCannotReadTaskHistory() {
        Task task = newTask(project, developer);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(tasks.findById(task.getId())).thenReturn(Optional.of(task));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(false);

        DomainException exception = assertThrows(DomainException.class, () -> service.history(task.getId()));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verify(histories, never()).findByTask_IdOrderByOccurredAtAsc(task.getId());
    }

    @Test
    void removedDeveloperCannotRespondToTaskAssignment() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(false);

        DomainException exception = assertThrows(DomainException.class, () ->
                service.respondToAssignment(task.getId(), AssignmentResponseRequest.Decision.ACCEPTED));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        assertEquals(AssignmentResponseStatus.PENDING, task.getAssignmentResponseStatus());
    }

    @Test
    void removedDeveloperCannotChangeTaskStatus() {
        Task task = task(project, developer);
        task.respondToAssignment(AssignmentResponseStatus.ACCEPTED);
        when(currentUser.requireApproved()).thenReturn(developer);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(members.existsByProject_IdAndUser_Id(project.getId(), developer.getId())).thenReturn(false);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.changeStatus(task.getId(), TaskStatus.IN_PROGRESS));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        assertEquals(TaskStatus.TO_DO, task.getStatus());
    }

    @Test
    void taskDatesMustBeValid() {
        when(currentUser.requireApproved()).thenReturn(manager);

        DomainException exception = assertThrows(DomainException.class,
                () -> service.create(new CreateTaskRequest("Task", "Details", project.getId(),
                        developer.getId(), TaskPriority.MEDIUM, LocalDate.now().plusDays(2), LocalDate.now())));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void archiveRecordsHistoryAndNotifiesAssignee() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        service.archive(task.getId());

        org.junit.jupiter.api.Assertions.assertNotNull(task.getArchivedAt());
        verify(histories).save(any(TaskHistory.class));
        verify(notifications).create(eq(developer), eq(manager), eq(task),
                eq("ARCHIVED"), eq("Task archived"), any(String.class));
    }

    @Test
    void taskCannotBeArchivedWhileAssociatedWithSprint() {
        Task task = task(project, developer);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));
        when(sprintTasks.existsByTask_Id(task.getId())).thenReturn(true);

        DomainException exception = assertThrows(DomainException.class, () -> service.archive(task.getId()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        org.junit.jupiter.api.Assertions.assertNull(task.getArchivedAt());
        verify(histories, never()).save(any(TaskHistory.class));
    }

    @Test
    void completedTaskCanBeArchivedFromCompletedProject() {
        Task task = task(project, developer);
        task.changeStatus(TaskStatus.DONE);
        project.changeStatus(ProjectStatus.COMPLETED);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        service.archive(task.getId());

        org.junit.jupiter.api.Assertions.assertNotNull(task.getArchivedAt());
        verify(histories).save(any(TaskHistory.class));
    }

    @Test
    void unfinishedTaskCannotBeArchivedFromCompletedProject() {
        Task task = task(project, developer);
        project.changeStatus(ProjectStatus.COMPLETED);
        when(currentUser.requireApproved()).thenReturn(manager);
        when(tasks.findActiveByIdForUpdate(task.getId())).thenReturn(Optional.of(task));
        when(projects.findActiveByIdForUpdate(project.getId())).thenReturn(Optional.of(project));
        when(assignments.findByProject_Id(project.getId())).thenReturn(Optional.of(
                assignment(project, manager, ProjectAssignment.ResponseStatus.ACCEPTED)));

        DomainException exception = assertThrows(DomainException.class, () -> service.archive(task.getId()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        org.junit.jupiter.api.Assertions.assertNull(task.getArchivedAt());
        verify(histories, never()).save(any(TaskHistory.class));
    }

    private CreateTaskRequest createRequest() {
        LocalDate start = LocalDate.now();
        return new CreateTaskRequest("Task", "Details", project.getId(), developer.getId(),
                TaskPriority.MEDIUM, start, start.plusDays(2));
    }

    private Task task(Project taskProject, User assignee) {
        Task task = newTask(taskProject, assignee);
        when(tasks.findByIdAndArchivedAtIsNull(task.getId())).thenReturn(Optional.of(task));
        return task;
    }

    private Task newTask(Project taskProject, User assignee) {
        LocalDate start = LocalDate.now();
        Task task = new Task("Task", "Details", taskProject, assignee, manager, TaskPriority.MEDIUM,
                start, start.plusDays(2));
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());
        return task;
    }

    private ProjectAssignment assignment(Project assignedProject, User assignedManager,
                                         ProjectAssignment.ResponseStatus responseStatus) {
        ProjectAssignment assignment = new ProjectAssignment(assignedProject, assignedManager, manager);
        ReflectionTestUtils.setField(assignment, "id", UUID.randomUUID());
        assignment.respond(responseStatus);
        return assignment;
    }

    private User user(Role role) {
        User user = new User("Test User", UUID.randomUUID() + "@example.test", "hash", role, AccountStatus.APPROVED);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
