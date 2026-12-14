package com.neuroforge.nexus.task;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.TaskAssignmentResponseRequest;
import com.neuroforge.nexus.api.dto.TaskHistoryResponse;
import com.neuroforge.nexus.api.dto.TaskReassignmentRequest;
import com.neuroforge.nexus.api.dto.TaskRequest;
import com.neuroforge.nexus.api.dto.TaskResponse;
import com.neuroforge.nexus.notification.Notification;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.project.ProjectMember;
import com.neuroforge.nexus.project.ProjectMemberRepository;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.project.WorkspaceProjectStatus;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.api.dto.TaskWorkflowStatusRequest;
import com.neuroforge.nexus.api.dto.TaskUpdateRequest;
import com.neuroforge.nexus.api.dto.WorkspaceTaskResponse;
import com.neuroforge.nexus.sprint.SprintTaskRepository;
import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Comparator;

@Service
public class TaskService {
    private final ProjectTaskRepository tasks;
    private final TaskHistoryRepository histories;
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final UserRepository users;
    private final NotificationRepository notifications;
    private final CurrentUser currentUser;
    private final SprintTaskRepository sprintTasks;

    public TaskService(
            ProjectTaskRepository tasks,
            TaskHistoryRepository histories,
            ProjectRepository projects,
            ProjectMemberRepository members,
            UserRepository users,
            NotificationRepository notifications,
            CurrentUser currentUser,
            SprintTaskRepository sprintTasks
    ) {
        this.tasks = tasks;
        this.histories = histories;
        this.projects = projects;
        this.members = members;
        this.users = users;
        this.notifications = notifications;
        this.currentUser = currentUser;
        this.sprintTasks = sprintTasks;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> visibleTasks() {
        User user = currentUser.require();
        return visibleTaskEntities(user).stream().map(TaskResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Page<WorkspaceTaskResponse> workspaceTasks(
            UUID projectId,
            UUID assigneeId,
            Priority priority,
            TaskWorkflowStatus status,
            AssignmentResponseStatus responseStatus,
            String search,
            UUID sprintId,
            Pageable pageable
    ) {
        if (pageable.getPageSize() > 100) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Page size cannot exceed 100.");
        }
        User user = currentUser.require();
        if (user.getRole() == Role.DEVELOPER && assigneeId != null && !assigneeId.equals(user.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You can only filter tasks assigned to you.");
        }
        Map<UUID, com.neuroforge.nexus.sprint.SprintTask> sprintByTask = new HashMap<>();
        if (sprintId != null) {
            sprintTasks.findBySprint_IdAndSprint_ArchivedAtIsNullOrderByTask_CreatedAtDesc(sprintId)
                    .forEach(item -> sprintByTask.put(item.getTask().getId(), item));
        }
        String normalizedSearch = search == null ? "" : search.trim().toLowerCase();
        List<ProjectTask> filtered = visibleTaskEntities(user).stream()
                .filter(task -> projectId == null || task.getProject().getId().equals(projectId))
                .filter(task -> assigneeId == null || task.getAssignee().getId().equals(assigneeId))
                .filter(task -> priority == null || task.getPriority() == priority)
                .filter(task -> status == null || task.getWorkflowStatus() == status)
                .filter(task -> responseStatus == null || task.getAssignmentResponseStatus() == responseStatus)
                .filter(task -> sprintId == null || sprintByTask.containsKey(task.getId()))
                .filter(task -> normalizedSearch.isEmpty()
                        || task.getTitle().toLowerCase().contains(normalizedSearch)
                        || task.getId().toString().equalsIgnoreCase(normalizedSearch))
                .sorted(Comparator.comparing(ProjectTask::getCreatedAt).reversed())
                .toList();
        List<WorkspaceTaskResponse> responses = filtered.stream()
                .map(task -> {
                    var sprintTask = sprintByTask.get(task.getId());
                    return WorkspaceTaskResponse.from(task,
                            sprintTask == null ? null : sprintTask.getSprint().getId(),
                            sprintTask == null ? null : sprintTask.getSprint().getName());
                })
                .toList();
        int from = (int) Math.min(pageable.getOffset(), responses.size());
        int to = Math.min(from + pageable.getPageSize(), responses.size());
        return new PageImpl<>(responses.subList(from, to), pageable, responses.size());
    }

    private List<ProjectTask> visibleTaskEntities(User user) {
        List<ProjectTask> visible = switch (user.getRole()) {
            case ADMIN -> tasks.findByArchivedAtIsNullOrderByCreatedAtDesc();
            case PROJECT_MANAGER -> tasks.findByProject_Manager_IdAndArchivedAtIsNullOrderByCreatedAtDesc(user.getId());
            case DEVELOPER -> tasks.findByAssigneeIdAndArchivedAtIsNullOrderByCreatedAtDesc(user.getId());
            case TESTER, DEVOPS_ENGINEER -> List.of();
        };
        return visible.stream()
                .filter(task -> task.getProject().getArchivedAt() == null)
                .toList();
    }

    @Transactional
    public TaskResponse create(TaskRequest request) {
        User manager = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(request.projectId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireAcceptedProjectManager(manager, project);
        LocalDate startDate = request.startDate() == null ? project.getStartDate() : request.startDate();
        if (startDate.isBefore(project.getStartDate()) || request.deadline().isBefore(startDate)
                || request.deadline().isAfter(project.getDeadline())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Task dates must fall within the project dates.");
        }
        User developer = approvedDeveloper(request.assigneeId());
        ProjectTask task = tasks.save(new ProjectTask(
                request.title().trim(), request.description().trim(), request.priority(),
                startDate, request.deadline(), project, developer, manager
        ));
        if (!members.existsByProjectIdAndUserId(project.getId(), developer.getId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST,
                    "Assign the developer to this project's team before assigning tasks.");
        }
        task.setStoryPoints(request.storyPoints());
        record(task, manager, "CREATED", null, null, "Task created.");
        record(task, manager, "ASSIGNED", null, developer.getId().toString(), "Task assigned.");
        notifyTask(developer, manager, task, "ASSIGNED", "Task assigned",
                manager.getFullName() + " assigned “" + task.getTitle() + "” in " + project.getName() + ".");
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse respond(UUID taskId, TaskStatus status) {
        if (status != TaskStatus.ACCEPTED && status != TaskStatus.REJECTED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "A task response must be accepted or rejected.");
        }
        User developer = currentUser.require();
        ProjectTask task = findActiveTask(taskId);
        if (developer.getRole() != Role.DEVELOPER
                || !task.getAssignee().getId().equals(developer.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You can only respond to tasks assigned to you.");
        }
        if (task.getStatus() != TaskStatus.ASSIGNED) {
            throw new DomainException(HttpStatus.CONFLICT, "This task has already received a response.");
        }
        task.respond(status);
        if (status == TaskStatus.ACCEPTED) task.getProject().markInProgress();
        record(task, developer, status == TaskStatus.ACCEPTED ? "ASSIGNMENT_ACCEPTED" : "ASSIGNMENT_DECLINED",
                AssignmentResponseStatus.PENDING.name(), task.getAssignmentResponseStatus().name(),
                "Task assignment " + task.getAssignmentResponseStatus().name().toLowerCase() + ".");
        notifyTask(task.getCreatedBy(), developer, task,
                status == TaskStatus.ACCEPTED ? "ASSIGNMENT_ACCEPTED" : "ASSIGNMENT_DECLINED",
                "Task " + (status == TaskStatus.ACCEPTED ? "accepted" : "declined"),
                developer.getFullName() + (status == TaskStatus.ACCEPTED ? " accepted " : " declined ")
                        + "“" + task.getTitle() + "”.");
        return TaskResponse.from(task);
    }

    @Transactional
    public WorkspaceTaskResponse update(UUID taskId, TaskUpdateRequest request) {
        User actor = currentUser.require();
        ProjectTask task = findActiveTask(taskId);
        requireAcceptedProjectManager(actor, task.getProject());
        requireWritableProject(task.getProject());
        LocalDate startDate = request.startDate();
        validateTaskDates(task.getProject(), startDate, request.dueDate());
        String oldDetails = task.getTitle() + "\n" + task.getDescription();
        Priority oldPriority = task.getPriority();
        Integer oldStoryPoints = task.getStoryPoints();
        String oldDates = task.getStartDate() + " to " + task.getDeadline();
        task.updateDetails(request.title().trim(), request.description().trim(), request.priority(),
                startDate, request.dueDate(), request.storyPoints());
        if (!oldDetails.equals(task.getTitle() + "\n" + task.getDescription())) {
            record(task, actor, "DETAILS_UPDATED", oldDetails, task.getTitle() + "\n" + task.getDescription(),
                    "Task details updated.");
        }
        if (oldPriority != task.getPriority()) {
            record(task, actor, "PRIORITY_CHANGED", oldPriority.name(), task.getPriority().name(),
                    "Task priority changed.");
        }
        if (!oldStoryPoints.equals(task.getStoryPoints())) {
            record(task, actor, "STORY_POINTS_CHANGED", oldStoryPoints.toString(), task.getStoryPoints().toString(),
                    "Task story points changed.");
        }
        String newDates = task.getStartDate() + " to " + task.getDeadline();
        if (!oldDates.equals(newDates)) {
            record(task, actor, "DATES_CHANGED", oldDates, newDates, "Task dates changed.");
        }
        notifyTask(task.getAssignee(), actor, task, "UPDATED", "Task updated", "Task updated: " + task.getTitle());
        return workspaceResponse(task);
    }

    @Transactional(readOnly = true)
    public WorkspaceTaskResponse get(UUID taskId) {
        User actor = currentUser.require();
        ProjectTask task = findActiveTask(taskId);
        if (actor.getRole() == Role.ADMIN) return workspaceResponse(task);
        if (actor.getRole() == Role.PROJECT_MANAGER) {
            requireProjectManager(actor, task.getProject());
            return workspaceResponse(task);
        }
        if (actor.getRole() == Role.DEVELOPER && task.getAssignee().getId().equals(actor.getId())) {
            return workspaceResponse(task);
        }
        throw new DomainException(HttpStatus.FORBIDDEN, "You cannot access this task.");
    }

    @Transactional
    public WorkspaceTaskResponse reassign(UUID taskId, TaskReassignmentRequest request) {
        User actor = currentUser.require();
        ProjectTask task = findActiveTask(taskId);
        requireAcceptedProjectManager(actor, task.getProject());
        requireWritableProject(task.getProject());
        User nextAssignee = approvedDeveloper(request.assigneeId());
        if (task.getAssignee().getId().equals(nextAssignee.getId())) {
            throw new DomainException(HttpStatus.CONFLICT, "The task is already assigned to this developer.");
        }
        if (!members.existsByProjectIdAndUserId(task.getProject().getId(), nextAssignee.getId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "The developer must be a project member.");
        }
        User previousAssignee = task.getAssignee();
        task.reassign(nextAssignee);
        record(task, actor, "REASSIGNED", previousAssignee.getId().toString(), nextAssignee.getId().toString(),
                "Task reassigned; assignment response reset to pending.");
        notifyTask(previousAssignee, actor, task, "REASSIGNED", "Task reassigned",
                "The task is no longer assigned to you: " + task.getTitle());
        notifyTask(nextAssignee, actor, task, "REASSIGNED", "Task reassigned",
                "You have been assigned: " + task.getTitle());
        return workspaceResponse(task);
    }

    @Transactional
    public WorkspaceTaskResponse respondToAssignment(UUID taskId, TaskAssignmentResponseRequest.Decision decision) {
        User developer = currentUser.require();
        ProjectTask task = findActiveTask(taskId);
        requireWritableProject(task.getProject());
        if (developer.getRole() != Role.DEVELOPER || !task.getAssignee().getId().equals(developer.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You can only respond to tasks assigned to you.");
        }
        if (task.getAssignmentResponseStatus() != AssignmentResponseStatus.PENDING) {
            throw new DomainException(HttpStatus.CONFLICT, "This task assignment has already received a response.");
        }
        AssignmentResponseStatus response = decision == TaskAssignmentResponseRequest.Decision.ACCEPTED
                ? AssignmentResponseStatus.ACCEPTED : AssignmentResponseStatus.DECLINED;
        task.respondToAssignment(response);
        if (response == AssignmentResponseStatus.ACCEPTED) task.getProject().markInProgress();
        record(task, developer, response == AssignmentResponseStatus.ACCEPTED
                        ? "ASSIGNMENT_ACCEPTED" : "ASSIGNMENT_DECLINED",
                AssignmentResponseStatus.PENDING.name(), response.name(),
                "Task assignment " + response.name().toLowerCase() + ".");
        notifyTask(task.getCreatedBy(), developer, task, "ASSIGNMENT_" + response.name(),
                "Task assignment " + response.name().toLowerCase(),
                developer.getFullName() + " " + response.name().toLowerCase() + " the task: " + task.getTitle());
        return workspaceResponse(task);
    }

    @Transactional
    public WorkspaceTaskResponse changeWorkflowStatus(UUID taskId, TaskWorkflowStatusRequest request) {
        User actor = currentUser.require();
        ProjectTask task = findActiveTask(taskId);
        requireWritableProject(task.getProject());
        if (actor.getRole() == Role.ADMIN) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Administrators have read-only access to tasks.");
        }
        boolean manager = actor.getRole() == Role.PROJECT_MANAGER;
        if (manager) {
            requireAcceptedProjectManager(actor, task.getProject());
        } else if (actor.getRole() != Role.DEVELOPER || !task.getAssignee().getId().equals(actor.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot change this task's status.");
        }
        if (!manager && task.getAssignmentResponseStatus() != AssignmentResponseStatus.ACCEPTED) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Accept the task assignment before changing its status.");
        }
        TaskWorkflowStatus previous = task.getWorkflowStatus();
        TaskWorkflowStatus next = request.status();
        if (previous == next) {
            throw new DomainException(HttpStatus.CONFLICT, "The task already has that status.");
        }
        if (!TaskWorkflowTransitions.isAllowed(previous, next, manager)) {
            throw new DomainException(HttpStatus.CONFLICT, "The requested task status transition is not allowed.");
        }
        task.changeWorkflowStatus(next);
        record(task, actor, next == TaskWorkflowStatus.DONE ? "COMPLETED"
                        : previous == TaskWorkflowStatus.DONE ? "REOPENED" : "STATUS_CHANGED",
                previous.name(), next.name(), "Task status changed from " + previous + " to " + next + ".");
        User recipient = manager ? task.getAssignee() : task.getCreatedBy();
        notifyTask(recipient, actor, task, next == TaskWorkflowStatus.DONE ? "COMPLETED"
                        : previous == TaskWorkflowStatus.DONE ? "REOPENED" : "STATUS_CHANGED",
                "Task status updated",
                actor.getFullName() + " changed " + task.getTitle() + " to " + next + ".");
        return workspaceResponse(task);
    }

    @Transactional
    public void archive(UUID taskId) {
        User actor = currentUser.require();
        ProjectTask task = findActiveTask(taskId);
        requireAcceptedProjectManager(actor, task.getProject());
        if (task.getProject().getWorkspaceStatus() == WorkspaceProjectStatus.COMPLETED
                && task.getWorkflowStatus() != TaskWorkflowStatus.DONE) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Only completed tasks can be archived from a completed project.");
        }
        if (sprintTasks.existsByTask_Id(taskId)) {
            throw new DomainException(HttpStatus.CONFLICT, "Remove the task from its sprint before archiving it.");
        }
        task.archive(actor);
        record(task, actor, "ARCHIVED", null, null, "Task archived.");
        notifyTask(task.getAssignee(), actor, task, "ARCHIVED", "Task archived",
                "The task has been archived: " + task.getTitle());
    }

    @Transactional(readOnly = true)
    public List<TaskHistoryResponse> history(UUID taskId) {
        User actor = currentUser.require();
        ProjectTask task = tasks.findById(taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Task not found."));
        if (actor.getRole() == Role.PROJECT_MANAGER) {
            requireProjectManager(actor, task.getProject());
        } else if (actor.getRole() == Role.DEVELOPER && !task.getAssignee().getId().equals(actor.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot view this task's history.");
        } else if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.PROJECT_MANAGER
                && actor.getRole() != Role.DEVELOPER) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot view this task's history.");
        }
        return histories.findByTaskIdOrderByOccurredAtAsc(taskId).stream().map(TaskHistoryResponse::from).toList();
    }

    private ProjectTask findActiveTask(UUID taskId) {
        ProjectTask task = tasks.findByIdAndArchivedAtIsNull(taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Task not found."));
        if (task.getProject().getArchivedAt() != null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "Task not found.");
        }
        return task;
    }

    private WorkspaceTaskResponse workspaceResponse(ProjectTask task) {
        var sprint = sprintTasks.findByTask_IdAndSprint_ArchivedAtIsNull(task.getId()).orElse(null);
        return WorkspaceTaskResponse.from(task,
                sprint == null ? null : sprint.getSprint().getId(),
                sprint == null ? null : sprint.getSprint().getName());
    }

    private User approvedDeveloper(UUID id) {
        User developer = users.findById(id)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Developer not found."));
        if (developer.getRole() != Role.DEVELOPER || developer.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved developer.");
        }
        return developer;
    }

    private void requireProjectManager(User actor, Project project) {
        if (actor.getRole() != Role.PROJECT_MANAGER || !project.getManager().getId().equals(actor.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You can only manage tasks in your own projects.");
        }
    }

    private void requireAcceptedProjectManager(User actor, Project project) {
        requireProjectManager(actor, project);
        if (!project.isAcknowledged()) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Accept the project assignment before managing its tasks.");
        }
    }

    private static void validateTaskDates(Project project, LocalDate start, LocalDate deadline) {
        if (start.isBefore(project.getStartDate()) || deadline.isBefore(start) || deadline.isAfter(project.getDeadline())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Task dates must fall within the project dates.");
        }
    }

    private static void requireWritableProject(Project project) {
        if (project.getWorkspaceStatus() == WorkspaceProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Tasks cannot be changed in a completed project.");
        }
    }

    private void record(ProjectTask task, User actor, String type, String previous, String next, String details) {
        histories.save(new TaskHistory(task, actor, type, previous, next, details));
    }

    private void notifyTask(User recipient, User actor, ProjectTask task, String eventType, String title, String message) {
        notifications.save(new Notification(recipient, actor, task, eventType, title, message));
    }
}
