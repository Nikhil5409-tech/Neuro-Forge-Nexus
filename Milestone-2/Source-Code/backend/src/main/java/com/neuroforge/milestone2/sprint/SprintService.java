package com.neuroforge.milestone2.sprint;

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
import com.neuroforge.milestone2.sprint.dto.CreateSprintRequest;
import com.neuroforge.milestone2.sprint.dto.SprintProgressResponse;
import com.neuroforge.milestone2.sprint.dto.SprintResponse;
import com.neuroforge.milestone2.sprint.dto.UpdateSprintRequest;
import com.neuroforge.milestone2.task.Task;
import com.neuroforge.milestone2.task.TaskRepository;
import com.neuroforge.milestone2.task.dto.TaskResponse;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SprintService {
    private final SprintRepository sprints;
    private final SprintTaskRepository sprintTasks;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final ProjectAssignmentRepository assignments;
    private final ProjectMemberRepository members;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final SprintProgressCalculator progressCalculator;

    public SprintService(
            SprintRepository sprints,
            SprintTaskRepository sprintTasks,
            ProjectRepository projects,
            TaskRepository tasks,
            ProjectAssignmentRepository assignments,
            ProjectMemberRepository members,
            CurrentUser currentUser,
            NotificationService notifications,
            SprintProgressCalculator progressCalculator
    ) {
        this.sprints = sprints;
        this.sprintTasks = sprintTasks;
        this.projects = projects;
        this.tasks = tasks;
        this.assignments = assignments;
        this.members = members;
        this.currentUser = currentUser;
        this.notifications = notifications;
        this.progressCalculator = progressCalculator;
    }

    @Transactional(readOnly = true)
    public Page<SprintResponse> list(UUID projectId, SprintStatus status, String search, Pageable pageable) {
        User actor = currentUser.requireApproved();
        validatePageSize(pageable);
        List<UUID> projectScope = readableProjectScope(actor);
        if (projectId != null) {
            Project project = findProject(projectId);
            requireProjectAccess(actor, project);
        }

        Specification<Sprint> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.isNull(root.get("archivedAt")));
            predicates.add(builder.isNull(root.get("project").get("archivedAt")));
            if (projectId != null) {
                predicates.add(builder.equal(root.get("project").get("id"), projectId));
            }
            if (projectScope != null) {
                predicates.add(projectScope.isEmpty()
                        ? builder.disjunction()
                        : root.get("project").get("id").in(projectScope));
            }
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("name")), pattern),
                        builder.like(builder.lower(root.get("goal")), pattern),
                        builder.like(builder.lower(root.get("description")), pattern)
                ));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        Page<Sprint> page = sprints.findAll(specification, pageable);
        Map<UUID, SprintProgressResponse> progress = progressCalculator.calculate(page.getContent());
        return page.map(sprint -> response(sprint, progress.get(sprint.getId())));
    }

    @Transactional(readOnly = true)
    public SprintResponse get(UUID sprintId) {
        User actor = currentUser.requireApproved();
        Sprint sprint = findSprint(sprintId);
        requireProjectAccess(actor, findProject(sprint.getProject().getId()));
        return response(sprint, progressCalculator.calculate(List.of(sprint)).get(sprint.getId()));
    }

    @Transactional
    public SprintResponse create(CreateSprintRequest request) {
        User actor = currentUser.requireApproved();
        requireManagerOrAdmin(actor);
        validateDates(request.startDate(), request.endDate());
        Project project = projects.findActiveByIdForUpdate(request.projectId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireManageProject(actor, project);
        requireProjectWritable(project);

        Sprint sprint = sprints.save(new Sprint(
                request.name().trim(),
                normalize(request.goal()),
                normalize(request.description()),
                project,
                request.startDate(),
                request.endDate()
        ));
        notifyProject(actor, project, "SPRINT_CREATED", "Sprint created",
                actor.getFullName() + " created sprint: " + sprint.getName(), sprint);
        return response(sprint, progressCalculator.calculate(List.of(sprint)).get(sprint.getId()));
    }

    @Transactional
    public SprintResponse update(UUID sprintId, UpdateSprintRequest request) {
        User actor = currentUser.requireApproved();
        Sprint initial = findSprint(sprintId);
        Project project = lockProject(initial.getProject().getId());
        Sprint sprint = lockSprint(sprintId);
        requireManageProject(actor, project);
        requireProjectWritable(project);
        requireSprintWritable(sprint);
        validateDates(request.startDate(), request.endDate());
        sprint.update(
                request.name().trim(),
                normalize(request.goal()),
                normalize(request.description()),
                request.startDate(),
                request.endDate()
        );
        return response(sprint, progressCalculator.calculate(List.of(sprint)).get(sprint.getId()));
    }

    @Transactional
    public SprintResponse changeStatus(UUID sprintId, SprintStatus nextStatus) {
        User actor = currentUser.requireApproved();
        Sprint initial = findSprint(sprintId);
        Project project = lockProject(initial.getProject().getId());
        Sprint sprint = lockSprint(sprintId);
        requireManageProject(actor, project);
        requireProjectWritable(project);
        requireSprintWritable(sprint);

        boolean validTransition = sprint.getStatus() == SprintStatus.PLANNED && nextStatus == SprintStatus.ACTIVE
                || sprint.getStatus() == SprintStatus.ACTIVE && nextStatus == SprintStatus.COMPLETED;
        if (!validTransition) {
            throw new DomainException(HttpStatus.CONFLICT, "The requested sprint status transition is not allowed.");
        }
        if (nextStatus == SprintStatus.COMPLETED) {
            SprintProgressResponse progress = progressCalculator.calculate(List.of(sprint)).get(sprint.getId());
            if (progress.remainingTasks() > 0) {
                throw new DomainException(HttpStatus.CONFLICT,
                        "Complete all tasks in the sprint before completing it.");
            }
        }

        sprint.changeStatus(nextStatus);
        String event = nextStatus == SprintStatus.ACTIVE ? "SPRINT_ACTIVATED" : "SPRINT_COMPLETED";
        String title = nextStatus == SprintStatus.ACTIVE ? "Sprint activated" : "Sprint completed";
        String verb = nextStatus == SprintStatus.ACTIVE ? "activated" : "completed";
        notifyProject(actor, project, event, title,
                actor.getFullName() + " " + verb + " sprint: " + sprint.getName(),
                sprint);
        return response(sprint, progressCalculator.calculate(List.of(sprint)).get(sprint.getId()));
    }

    @Transactional
    public void archive(UUID sprintId) {
        User actor = currentUser.requireApproved();
        Sprint initial = findSprint(sprintId);
        Project project = lockProject(initial.getProject().getId());
        Sprint sprint = lockSprint(sprintId);
        requireManageProject(actor, project);
        sprintTasks.deleteBySprint_Id(sprintId);
        sprint.archive(actor);
    }

    @Transactional(readOnly = true)
    public SprintProgressResponse progress(UUID sprintId) {
        User actor = currentUser.requireApproved();
        Sprint sprint = findSprint(sprintId);
        requireProjectAccess(actor, findProject(sprint.getProject().getId()));
        return progressCalculator.calculate(List.of(sprint)).get(sprint.getId());
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> tasks(UUID sprintId, Pageable pageable) {
        User actor = currentUser.requireApproved();
        validatePageSize(pageable);
        Sprint sprint = findSprint(sprintId);
        requireProjectAccess(actor, findProject(sprint.getProject().getId()));
        Page<SprintTask> page = actor.getRole() == Role.DEVELOPER
                ? sprintTasks.findBySprint_IdAndTask_Assignee_Id(
                        sprintId, actor.getId(), pageable)
                : sprintTasks.findBySprint_Id(sprintId, pageable);
        return page.map(sprintTask -> TaskResponse.from(
                sprintTask.getTask(),
                sprint.getId(),
                sprint.getName()
        ));
    }

    @Transactional
    public SprintResponse addTask(UUID sprintId, UUID taskId) {
        User actor = currentUser.requireApproved();
        Sprint initial = findSprint(sprintId);
        Project project = lockProject(initial.getProject().getId());
        Sprint sprint = lockSprint(sprintId);
        requireManageProject(actor, project);
        requireProjectWritable(project);
        requireSprintWritable(sprint);

        Task task = tasks.findActiveByIdForUpdate(taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Task not found."));
        if (!task.getProject().getId().equals(project.getId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "The task must belong to the sprint's project.");
        }
        if (sprintTasks.existsBySprint_IdAndTask_Id(sprintId, taskId)) {
            throw new DomainException(HttpStatus.CONFLICT, "The task is already associated with this sprint.");
        }
        if (sprintTasks.existsByTask_Id(taskId)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "A task can be associated with only one non-archived sprint.");
        }
        sprintTasks.save(new SprintTask(sprint, task));
        notifyProject(actor, project, "SPRINT_TASK_ADDED", "Task added to sprint",
                actor.getFullName() + " added task \"" + task.getTitle() + "\" to sprint: " + sprint.getName(),
                sprint);
        return response(sprint, progressCalculator.calculate(List.of(sprint)).get(sprint.getId()));
    }

    @Transactional
    public SprintResponse removeTask(UUID sprintId, UUID taskId) {
        User actor = currentUser.requireApproved();
        Sprint initial = findSprint(sprintId);
        Project project = lockProject(initial.getProject().getId());
        Sprint sprint = lockSprint(sprintId);
        requireManageProject(actor, project);
        requireProjectWritable(project);
        requireSprintWritable(sprint);

        SprintTask association = sprintTasks.findBySprint_IdAndTask_Id(sprintId, taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND,
                        "The task is not associated with this sprint."));
        sprintTasks.delete(association);
        notifyProject(actor, project, "SPRINT_TASK_REMOVED", "Task removed from sprint",
                actor.getFullName() + " removed task \"" + association.getTask().getTitle()
                        + "\" from sprint: " + sprint.getName(), sprint);
        return response(sprint, progressCalculator.calculate(List.of(sprint)).get(sprint.getId()));
    }

    private SprintResponse response(Sprint sprint, SprintProgressResponse progress) {
        return new SprintResponse(
                sprint.getId(),
                sprint.getName(),
                sprint.getGoal(),
                sprint.getDescription(),
                sprint.getProject().getId(),
                sprint.getProject().getName(),
                sprint.getStartDate(),
                sprint.getEndDate(),
                sprint.getStatus(),
                progress.totalTasks(),
                progress.completedTasks(),
                progress.remainingTasks(),
                progress.completionPercentage(),
                sprint.getCreatedAt(),
                sprint.getUpdatedAt()
        );
    }

    private Sprint findSprint(UUID sprintId) {
        return sprints.findByIdAndArchivedAtIsNull(sprintId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Sprint not found."));
    }

    private Sprint lockSprint(UUID sprintId) {
        return sprints.findActiveByIdForUpdate(sprintId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Sprint not found."));
    }

    private Project findProject(UUID projectId) {
        return projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private Project lockProject(UUID projectId) {
        return projects.findActiveByIdForUpdate(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private List<UUID> readableProjectScope(User actor) {
        if (actor.getRole() == Role.ADMIN) return null;
        if (actor.getRole() == Role.PROJECT_MANAGER) {
            return assignments.findByManager_IdOrderByAssignedAtDesc(actor.getId()).stream()
                    .map(ProjectAssignment::getProject)
                    .filter(project -> project.getArchivedAt() == null)
                    .map(Project::getId).distinct().toList();
        }
        if (actor.getRole() == Role.DEVELOPER) {
            return members.findByUser_IdOrderByProject_CreatedAtDesc(actor.getId()).stream()
                    .map(ProjectMember::getProject)
                    .filter(project -> project.getArchivedAt() == null)
                    .map(Project::getId).distinct().toList();
        }
        throw forbidden();
    }

    private void requireProjectAccess(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() == Role.PROJECT_MANAGER
                && assignments.findByProject_Id(project.getId())
                .map(assignment -> assignment.getManager().getId().equals(actor.getId())).orElse(false)) return;
        if (actor.getRole() == Role.DEVELOPER
                && members.existsByProject_IdAndUser_Id(project.getId(), actor.getId())) return;
        throw forbidden();
    }

    private void requireManageProject(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() != Role.PROJECT_MANAGER) throw forbidden();
        ProjectAssignment assignment = assignments.findByProject_Id(project.getId())
                .filter(value -> value.getManager().getId().equals(actor.getId()))
                .orElseThrow(() -> new DomainException(HttpStatus.FORBIDDEN,
                        "You can only manage sprints in projects assigned to you."));
        if (assignment.getResponseStatus() != ProjectAssignment.ResponseStatus.ACCEPTED) {
            throw new DomainException(HttpStatus.FORBIDDEN,
                    "Accept the project assignment before managing its sprints.");
        }
    }

    private void notifyProject(
            User actor,
            Project project,
            String event,
            String title,
            String message,
            Sprint sprint
    ) {
        Map<UUID, User> recipients = new LinkedHashMap<>();
        assignments.findByProject_Id(project.getId()).map(ProjectAssignment::getManager)
                .filter(user -> user.getAccountStatus() == AccountStatus.APPROVED)
                .ifPresent(user -> recipients.put(user.getId(), user));
        members.findByProject_Id(project.getId()).stream()
                .map(ProjectMember::getUser)
                .filter(user -> user.getAccountStatus() == AccountStatus.APPROVED)
                .forEach(user -> recipients.put(user.getId(), user));
        recipients.values().stream()
                .filter(user -> !user.getId().equals(actor.getId()))
                .forEach(user -> notifications.createSprint(user, actor, sprint, event, title, message));
    }

    private void requireManagerOrAdmin(User actor) {
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.PROJECT_MANAGER) throw forbidden();
    }

    private static void requireProjectWritable(Project project) {
        if (project.getStatus() == ProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Sprints cannot be changed in a completed project.");
        }
    }

    private static void requireSprintWritable(Sprint sprint) {
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "A completed sprint cannot be changed.");
        }
    }

    private static void validateDates(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Sprint end date cannot be before its start date.");
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static void validatePageSize(Pageable pageable) {
        if (pageable.getPageSize() > 100) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Page size cannot exceed 100.");
        }
    }

    private static DomainException forbidden() {
        return new DomainException(HttpStatus.FORBIDDEN, "You do not have permission to access these sprints.");
    }
}
