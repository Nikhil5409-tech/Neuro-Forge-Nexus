package com.neuroforge.milestone2.task;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.notification.NotificationService;
import com.neuroforge.milestone2.project.Project;
import com.neuroforge.milestone2.project.ProjectAssignment;
import com.neuroforge.milestone2.project.ProjectAssignmentRepository;
import com.neuroforge.milestone2.project.ProjectMember;
import com.neuroforge.milestone2.project.ProjectMemberRepository;
import com.neuroforge.milestone2.project.ProjectRepository;
import com.neuroforge.milestone2.project.ProjectStatus;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.sprint.SprintStatus;
import com.neuroforge.milestone2.sprint.SprintTask;
import com.neuroforge.milestone2.sprint.SprintTaskRepository;
import com.neuroforge.milestone2.task.dto.AssignmentResponseRequest;
import com.neuroforge.milestone2.task.dto.CreateTaskRequest;
import com.neuroforge.milestone2.task.dto.ReassignTaskRequest;
import com.neuroforge.milestone2.task.dto.TaskHistoryResponse;
import com.neuroforge.milestone2.task.dto.TaskResponse;
import com.neuroforge.milestone2.task.dto.UpdateTaskRequest;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import com.neuroforge.milestone2.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TaskService {
    private final TaskRepository tasks;
    private final TaskHistoryRepository histories;
    private final ProjectRepository projects;
    private final ProjectAssignmentRepository assignments;
    private final ProjectMemberRepository members;
    private final UserRepository users;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final SprintTaskRepository sprintTasks;

    public TaskService(
            TaskRepository tasks,
            TaskHistoryRepository histories,
            ProjectRepository projects,
            ProjectAssignmentRepository assignments,
            ProjectMemberRepository members,
            UserRepository users,
            CurrentUser currentUser,
            NotificationService notifications,
            SprintTaskRepository sprintTasks
    ) {
        this.tasks = tasks;
        this.histories = histories;
        this.projects = projects;
        this.assignments = assignments;
        this.members = members;
        this.users = users;
        this.currentUser = currentUser;
        this.notifications = notifications;
        this.sprintTasks = sprintTasks;
    }

    @Transactional
    public TaskResponse create(CreateTaskRequest request) {
        User actor = currentUser.requireApproved();
        requireManagerOrAdmin(actor);
        validateDates(request.startDate(), request.dueDate());
        Project project = projects.findActiveByIdForUpdate(request.projectId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectEligible(project);
        requireManageProject(actor, project, actor.getRole() == Role.PROJECT_MANAGER);
        User assignee = findEligibleDeveloper(project, request.assigneeId());

        Task task = tasks.save(new Task(
                request.title().trim(),
                request.description().trim(),
                project,
                assignee,
                actor,
                request.priority(),
                request.startDate(),
                request.dueDate()
        ));
        record(task, actor, TaskEventType.CREATED, null, null, "Task created.");
        record(task, actor, TaskEventType.ASSIGNED, null, assignee.getId().toString(), "Task assigned.");
        notifyUser(assignee, actor, task, "ASSIGNED", "Task assigned", "You have been assigned: " + task.getTitle());
        return TaskResponse.from(task);
    }

    @Transactional(readOnly = true)
    public TaskResponse get(UUID taskId) {
        User actor = currentUser.requireApproved();
        Task task = findActiveTask(taskId);
        requireTaskReadAccess(actor, task);
        return TaskResponse.from(task);
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> list(
            UUID projectId,
            UUID assigneeId,
            TaskPriority priority,
            TaskStatus status,
            AssignmentResponseStatus responseStatus,
            String search,
            UUID sprintId,
            Pageable pageable
    ) {
        User actor = currentUser.requireApproved();
        if (pageable.getPageSize() > 100) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Page size cannot exceed 100.");
        }

        List<UUID> permittedProjectIds = null;
        UUID requiredAssigneeId = null;
        if (actor.getRole() == Role.PROJECT_MANAGER) {
            permittedProjectIds = assignments.findByManager_IdOrderByAssignedAtDesc(actor.getId()).stream()
                    .map(ProjectAssignment::getProject)
                    .filter(project -> project.getArchivedAt() == null)
                    .map(Project::getId)
                    .distinct()
                    .toList();
        } else if (actor.getRole() == Role.DEVELOPER) {
            if (assigneeId != null && !assigneeId.equals(actor.getId())) {
                throw new DomainException(HttpStatus.FORBIDDEN, "You can only filter tasks assigned to you.");
            }
            requiredAssigneeId = actor.getId();
            permittedProjectIds = members.findByUser_IdOrderByProject_CreatedAtDesc(actor.getId()).stream()
                    .map(ProjectMember::getProject)
                    .filter(project -> project.getArchivedAt() == null)
                    .map(Project::getId)
                    .distinct()
                    .toList();
        } else if (actor.getRole() != Role.ADMIN) {
            throw forbidden();
        }

        List<UUID> scopedProjectIds = permittedProjectIds;
        UUID scopedAssigneeId = requiredAssigneeId;
        Specification<Task> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.isNull(root.get("archivedAt")));
            predicates.add(builder.isNull(root.get("project").get("archivedAt")));
            if (projectId != null) {
                predicates.add(builder.equal(root.get("project").get("id"), projectId));
            }
            if (scopedProjectIds != null) {
                predicates.add(scopedProjectIds.isEmpty()
                        ? builder.disjunction()
                        : root.get("project").get("id").in(scopedProjectIds));
            }
            if (scopedAssigneeId != null) {
                predicates.add(builder.equal(root.get("assignee").get("id"), scopedAssigneeId));
            } else if (assigneeId != null) {
                predicates.add(builder.equal(root.get("assignee").get("id"), assigneeId));
            }
            if (priority != null) predicates.add(builder.equal(root.get("priority"), priority));
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (responseStatus != null) {
                predicates.add(builder.equal(root.get("assignmentResponseStatus"), responseStatus));
            }
            if (sprintId != null) {
                Subquery<UUID> sprintTaskIds = query.subquery(UUID.class);
                Root<SprintTask> sprintTask = sprintTaskIds.from(SprintTask.class);
                sprintTaskIds.select(sprintTask.<Task>get("task").<UUID>get("id"))
                        .where(
                                builder.equal(sprintTask.get("sprint").get("id"), sprintId),
                                builder.isNull(sprintTask.get("sprint").get("archivedAt"))
                        );
                predicates.add(root.get("id").in(sprintTaskIds));
            }
            if (search != null && !search.isBlank()) {
                String normalizedSearch = "%" + search.trim().toLowerCase() + "%";
                Predicate titleMatch = builder.like(builder.lower(root.get("title")), normalizedSearch);
                try {
                    Predicate idMatch = builder.equal(root.get("id"), UUID.fromString(search.trim()));
                    predicates.add(builder.or(titleMatch, idMatch));
                } catch (IllegalArgumentException ignored) {
                    predicates.add(titleMatch);
                }
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        Page<Task> page = tasks.findAll(specification, pageable);
        List<UUID> taskIds = page.getContent().stream().map(Task::getId).toList();
        Map<UUID, SprintTask> sprintByTaskId = new HashMap<>();
        if (!taskIds.isEmpty()) {
            sprintTasks.findByTask_IdInAndSprint_ArchivedAtIsNull(taskIds)
                    .forEach(sprintTask -> sprintByTaskId.put(sprintTask.getTask().getId(), sprintTask));
        }
        return page.map(task -> {
            SprintTask sprintTask = sprintByTaskId.get(task.getId());
            return sprintTask == null
                    ? TaskResponse.from(task)
                    : TaskResponse.from(task, sprintTask.getSprint().getId(), sprintTask.getSprint().getName());
        });
    }

    @Transactional
    public TaskResponse update(UUID taskId, UpdateTaskRequest request) {
        User actor = currentUser.requireApproved();
        Task initial = findActiveTask(taskId);
        requireManagerOrAdmin(actor);
        Project lockedProject = lockProject(initial);
        Task task = findActiveTaskForUpdate(taskId);
        requireManageProject(actor, lockedProject, false);
        requireProjectWritable(lockedProject);
        requireTaskMutableSprint(taskId);
        validateDates(request.startDate(), request.dueDate());

        String oldTitle = task.getTitle();
        String oldDescription = task.getDescription();
        TaskPriority oldPriority = task.getPriority();
        LocalDate oldStartDate = task.getStartDate();
        LocalDate oldDueDate = task.getDueDate();
        task.updateDetails(
                request.title().trim(),
                request.description().trim(),
                request.priority(),
                request.startDate(),
                request.dueDate()
        );
        boolean detailsChanged = !oldTitle.equals(task.getTitle()) || !oldDescription.equals(task.getDescription());
        boolean priorityChanged = oldPriority != task.getPriority();
        boolean datesChanged = !oldStartDate.equals(task.getStartDate()) || !oldDueDate.equals(task.getDueDate());
        List<String> changedParts = new ArrayList<>();
        if (detailsChanged) {
            record(task, actor, TaskEventType.DETAILS_UPDATED,
                    oldTitle + "\n" + oldDescription, task.getTitle() + "\n" + task.getDescription(),
                    "Task details updated.");
            changedParts.add("details");
        }
        if (priorityChanged) {
            record(task, actor, TaskEventType.PRIORITY_CHANGED, oldPriority.name(), task.getPriority().name(),
                    "Task priority changed.");
            changedParts.add("priority");
        }
        if (datesChanged) {
            record(task, actor, TaskEventType.DATES_CHANGED, oldStartDate + " to " + oldDueDate,
                    task.getStartDate() + " to " + task.getDueDate(), "Task dates changed.");
            changedParts.add("schedule");
        }
        if (!changedParts.isEmpty()) {
            notifyUser(task.getAssignee(), actor, task, "UPDATED", "Task updated",
                    "Task updated (" + String.join(", ", changedParts) + "): " + task.getTitle());
        }
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse reassign(UUID taskId, ReassignTaskRequest request) {
        User actor = currentUser.requireApproved();
        Task initial = findActiveTask(taskId);
        requireManagerOrAdmin(actor);
        Project lockedProject = lockProject(initial);
        Task task = findActiveTaskForUpdate(taskId);
        requireManageProject(actor, lockedProject, false);
        requireProjectWritable(lockedProject);
        requireTaskMutableSprint(taskId);
        User previousAssignee = task.getAssignee();
        User nextAssignee = findEligibleDeveloper(task.getProject(), request.developerId());
        if (previousAssignee.getId().equals(nextAssignee.getId())) {
            throw new DomainException(HttpStatus.CONFLICT, "The task is already assigned to this developer.");
        }

        task.reassign(nextAssignee);
        record(task, actor, TaskEventType.REASSIGNED, previousAssignee.getId().toString(),
                nextAssignee.getId().toString(), "Task reassigned; assignment response reset to pending.");
        notifyUser(previousAssignee, actor, task, "REASSIGNED", "Task reassigned",
                "The task is no longer assigned to you: " + task.getTitle());
        notifyUser(nextAssignee, actor, task, "REASSIGNED", "Task reassigned",
                "You have been assigned: " + task.getTitle());
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse respondToAssignment(UUID taskId, AssignmentResponseRequest.Decision decision) {
        User actor = currentUser.requireApproved();
        Task initial = findActiveTask(taskId);
        Project lockedProject = lockProject(initial);
        Task task = findActiveTaskForUpdate(taskId);
        if (actor.getRole() != Role.DEVELOPER || !task.getAssignee().getId().equals(actor.getId())) throw forbidden();
        requireProjectMembership(actor, task);
        requireProjectWritable(lockedProject);
        requireTaskMutableSprint(taskId);
        if (task.getAssignmentResponseStatus() != AssignmentResponseStatus.PENDING) {
            throw new DomainException(HttpStatus.CONFLICT, "This task assignment has already received a response.");
        }

        AssignmentResponseStatus response = decision == AssignmentResponseRequest.Decision.ACCEPTED
                ? AssignmentResponseStatus.ACCEPTED
                : AssignmentResponseStatus.DECLINED;
        task.respondToAssignment(response);
        TaskEventType eventType = response == AssignmentResponseStatus.ACCEPTED
                ? TaskEventType.ASSIGNMENT_ACCEPTED
                : TaskEventType.ASSIGNMENT_DECLINED;
        record(task, actor, eventType, AssignmentResponseStatus.PENDING.name(), response.name(),
                "Task assignment " + response.name().toLowerCase() + ".");
        notifyProjectManager(task, actor, eventType.name(),
                "Task assignment " + response.name().toLowerCase(),
                actor.getFullName() + " " + response.name().toLowerCase() + " the task: " + task.getTitle());
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse changeStatus(UUID taskId, TaskStatus nextStatus) {
        User actor = currentUser.requireApproved();
        Task initial = findActiveTask(taskId);
        Project lockedProject = lockProject(initial);
        Task task = findActiveTaskForUpdate(taskId);
        boolean manager = actor.getRole() == Role.PROJECT_MANAGER;
        if (manager) {
            requireManageProject(actor, lockedProject, false);
            requireProjectWritable(lockedProject);
        } else if (actor.getRole() != Role.DEVELOPER
                || !task.getAssignee().getId().equals(actor.getId())) {
            throw forbidden();
        } else {
            requireProjectMembership(actor, task);
            requireProjectWritable(lockedProject);
        }
        requireTaskMutableSprint(taskId);
        if (!manager && task.getAssignmentResponseStatus() != AssignmentResponseStatus.ACCEPTED) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Accept the task assignment before changing its status.");
        }

        TaskStatus previousStatus = task.getStatus();
        if (previousStatus == nextStatus) {
            throw new DomainException(HttpStatus.CONFLICT, "The task already has that status.");
        }
        boolean validTransition = switch (previousStatus) {
            case TO_DO -> nextStatus == TaskStatus.IN_PROGRESS;
            case IN_PROGRESS -> nextStatus == TaskStatus.TO_DO || nextStatus == TaskStatus.DONE;
            case DONE -> manager && nextStatus == TaskStatus.IN_PROGRESS;
        };
        if (!validTransition) {
            throw new DomainException(HttpStatus.CONFLICT, "The requested task status transition is not allowed.");
        }

        task.changeStatus(nextStatus);
        TaskEventType eventType = nextStatus == TaskStatus.DONE
                ? TaskEventType.COMPLETED
                : previousStatus == TaskStatus.DONE ? TaskEventType.REOPENED : TaskEventType.STATUS_CHANGED;
        record(task, actor, eventType, previousStatus.name(), nextStatus.name(),
                "Task status changed from " + previousStatus + " to " + nextStatus + ".");
        String message = actor.getFullName() + " changed " + task.getTitle() + " to " + nextStatus + ".";
        if (manager) {
            notifyUser(task.getAssignee(), actor, task, eventType.name(), "Task status updated", message);
        } else {
            notifyProjectManager(task, actor, eventType.name(), "Task status updated", message);
        }
        return TaskResponse.from(task);
    }

    @Transactional
    public void archive(UUID taskId) {
        User actor = currentUser.requireApproved();
        Task initial = findActiveTask(taskId);
        Project project = lockProject(initial);
        Task task = findActiveTaskForUpdate(taskId);
        requireManagerOrAdmin(actor);
        requireProjectOwnership(actor, project);
        if (project.getStatus() == ProjectStatus.COMPLETED && task.getStatus() != TaskStatus.DONE) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Only completed tasks can be archived from a completed project.");
        }
        if (sprintTasks.existsByTask_Id(taskId)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Remove the task from its sprint before archiving it.");
        }
        task.archive(actor);
        record(task, actor, TaskEventType.ARCHIVED, null, null, "Task archived.");
        notifyUser(task.getAssignee(), actor, task, "ARCHIVED", "Task archived",
                "The task has been archived: " + task.getTitle());
    }

    @Transactional(readOnly = true)
    public List<TaskHistoryResponse> history(UUID taskId) {
        User actor = currentUser.requireApproved();
        Task task = tasks.findById(taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Task not found."));
        requireTaskReadAccess(actor, task);
        return histories.findByTask_IdOrderByOccurredAtAsc(taskId).stream()
                .map(TaskHistoryResponse::from)
                .toList();
    }

    private Task findActiveTask(UUID taskId) {
        return tasks.findByIdAndArchivedAtIsNull(taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Task not found."));
    }

    private Task findActiveTaskForUpdate(UUID taskId) {
        return tasks.findActiveByIdForUpdate(taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Task not found."));
    }

    private User findEligibleDeveloper(Project project, UUID developerId) {
        User developer = users.findByIdForUpdate(developerId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Developer not found."));
        if (developer.getRole() != Role.DEVELOPER || developer.getAccountStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved developer.");
        }
        if (!members.existsByProject_IdAndUser_Id(project.getId(), developerId)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "The developer must be a member of the project.");
        }
        return developer;
    }

    private void requireTaskReadAccess(User actor, Task task) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() == Role.PROJECT_MANAGER) {
            requireProjectOwnership(actor, task.getProject());
            return;
        }
        if (actor.getRole() == Role.DEVELOPER && task.getAssignee().getId().equals(actor.getId())) {
            requireProjectMembership(actor, task);
            return;
        }
        throw forbidden();
    }

    private void requireManageProject(User actor, Project project, boolean requireAcceptedAssignment) {
        ProjectAssignment assignment = requireProjectOwnership(actor, project);
        requireProjectWritable(project);
        if (requireAcceptedAssignment && assignment != null
                && assignment.getResponseStatus() != ProjectAssignment.ResponseStatus.ACCEPTED) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Accept the project assignment before creating tasks.");
        }
    }

    private ProjectAssignment requireProjectOwnership(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return null;
        if (actor.getRole() != Role.PROJECT_MANAGER) throw forbidden();
        ProjectAssignment assignment = assignments.findByProject_Id(project.getId())
                .filter(value -> value.getManager().getId().equals(actor.getId()))
                .orElseThrow(() -> new DomainException(HttpStatus.FORBIDDEN, "You can only manage tasks in projects assigned to you."));
        return assignment;
    }

    private void requireProjectMembership(User actor, Task task) {
        if (!members.existsByProject_IdAndUser_Id(task.getProject().getId(), actor.getId())) {
            throw forbidden();
        }
    }

    private Project lockProject(Task task) {
        return projects.findActiveByIdForUpdate(task.getProject().getId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private void requireTaskMutableSprint(UUID taskId) {
        if (sprintTasks.existsByTask_IdAndSprint_Status(taskId, SprintStatus.COMPLETED)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Tasks in completed sprints cannot be changed.");
        }
    }

    private static void requireProjectWritable(Project project) {
        if (project.getArchivedAt() != null || project.getStatus() == ProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Tasks cannot be changed in a completed or archived project.");
        }
    }

    private static void requireProjectEligible(Project project) {
        if (project.getStatus() == ProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Tasks cannot be created for a completed project.");
        }
    }

    private static void requireManagerOrAdmin(User actor) {
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.PROJECT_MANAGER) throw forbidden();
    }

    private void notifyProjectManager(Task task, User actor, String eventType, String title, String message) {
        assignments.findByProject_Id(task.getProject().getId())
                .map(ProjectAssignment::getManager)
                .ifPresent(manager -> notifyUser(manager, actor, task, eventType, title, message));
    }

    private void notifyUser(User recipient, User actor, Task task, String eventType, String title, String message) {
        if (!recipient.getId().equals(actor.getId())) {
            notifications.create(recipient, actor, task, eventType, title, message);
        }
    }

    private void record(Task task, User actor, TaskEventType type, String previousValue, String newValue,
                        String description) {
        histories.save(new TaskHistory(task, actor, type, previousValue, newValue, description));
    }

    private static void validateDates(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Task due date cannot be before its start date.");
        }
    }

    private static DomainException forbidden() {
        return new DomainException(HttpStatus.FORBIDDEN, "You do not have permission to perform this task action.");
    }
}
