package com.neuroforge.nexus.sprint;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.SprintCreateRequest;
import com.neuroforge.nexus.api.dto.SprintProgressResponse;
import com.neuroforge.nexus.api.dto.SprintResponse;
import com.neuroforge.nexus.api.dto.SprintUpdateRequest;
import com.neuroforge.nexus.api.dto.WorkspaceTaskResponse;
import com.neuroforge.nexus.notification.Notification;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.project.ProjectMember;
import com.neuroforge.nexus.project.ProjectMemberRepository;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.project.WorkspaceProjectStatus;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.task.ProjectTask;
import com.neuroforge.nexus.task.ProjectTaskRepository;
import com.neuroforge.nexus.task.TaskWorkflowStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SprintService {
    private final SprintRepository sprints;
    private final SprintTaskRepository sprintTasks;
    private final ProjectRepository projects;
    private final ProjectTaskRepository tasks;
    private final ProjectMemberRepository members;
    private final NotificationRepository notifications;
    private final CurrentUser currentUser;
    private final SprintProgressCalculator progressCalculator;

    public SprintService(
            SprintRepository sprints,
            SprintTaskRepository sprintTasks,
            ProjectRepository projects,
            ProjectTaskRepository tasks,
            ProjectMemberRepository members,
            NotificationRepository notifications,
            CurrentUser currentUser,
            SprintProgressCalculator progressCalculator
    ) {
        this.sprints = sprints;
        this.sprintTasks = sprintTasks;
        this.projects = projects;
        this.tasks = tasks;
        this.members = members;
        this.notifications = notifications;
        this.currentUser = currentUser;
        this.progressCalculator = progressCalculator;
    }

    @Transactional(readOnly = true)
    public Page<SprintResponse> list(UUID projectId, SprintStatus status, String search, Pageable pageable) {
        if (pageable.getPageSize() > 100) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Page size cannot exceed 100.");
        }
        User actor = currentUser.require();
        List<Sprint> readable = sprints.findByArchivedAtIsNullOrderByStartDateDesc().stream()
                .filter(sprint -> projectId == null || sprint.getProject().getId().equals(projectId))
                .filter(sprint -> status == null || sprint.getStatus() == status)
                .filter(sprint -> search == null || search.isBlank()
                        || sprint.getName().toLowerCase().contains(search.trim().toLowerCase())
                        || sprint.getDescription() != null
                        && sprint.getDescription().toLowerCase().contains(search.trim().toLowerCase())
                        || sprint.getGoal() != null
                        && sprint.getGoal().toLowerCase().contains(search.trim().toLowerCase()))
                .filter(sprint -> canRead(actor, sprint.getProject()))
                .toList();
        int from = (int) Math.min(pageable.getOffset(), readable.size());
        int to = Math.min(from + pageable.getPageSize(), readable.size());
        List<SprintResponse> content = readable.subList(from, to).stream().map(this::response).toList();
        return new PageImpl<>(content, pageable, readable.size());
    }

    @Transactional(readOnly = true)
    public SprintResponse get(UUID sprintId) {
        User actor = currentUser.require();
        Sprint sprint = findSprint(sprintId);
        requireProjectAccess(actor, sprint.getProject());
        return response(sprint);
    }

    @Transactional
    public SprintResponse create(SprintCreateRequest request) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(request.projectId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireManageProject(actor, project);
        requireWritableProject(project);
        validateDates(request.startDate(), request.endDate());
        Sprint sprint = sprints.save(new Sprint(
                request.name().trim(), normalize(request.goal()), normalize(request.description()),
                project, request.startDate(), request.endDate()
        ));
        notifyProject(project, actor, sprint, "SPRINT_CREATED", "Sprint created",
                actor.getFullName() + " created sprint: " + sprint.getName());
        return response(sprint);
    }

    @Transactional
    public SprintResponse update(UUID sprintId, SprintUpdateRequest request) {
        User actor = currentUser.require();
        Sprint sprint = findSprint(sprintId);
        Project project = sprint.getProject();
        requireManageProject(actor, project);
        requireWritableProject(project);
        requireWritableSprint(sprint);
        validateDates(request.startDate(), request.endDate());
        sprint.update(request.name().trim(), normalize(request.goal()), normalize(request.description()),
                request.startDate(), request.endDate());
        notifyProject(project, actor, sprint, "SPRINT_UPDATED", "Sprint updated",
                actor.getFullName() + " updated sprint: " + sprint.getName());
        return response(sprint);
    }

    @Transactional
    public SprintResponse changeStatus(UUID sprintId, SprintStatus nextStatus) {
        User actor = currentUser.require();
        Sprint sprint = findSprint(sprintId);
        Project project = sprint.getProject();
        requireManageProject(actor, project);
        requireWritableProject(project);
        requireWritableSprint(sprint);
        boolean allowed = sprint.getStatus() == SprintStatus.PLANNED && nextStatus == SprintStatus.ACTIVE
                || sprint.getStatus() == SprintStatus.ACTIVE && nextStatus == SprintStatus.COMPLETED;
        if (!allowed) {
            throw new DomainException(HttpStatus.CONFLICT, "The requested sprint status transition is not allowed.");
        }
        if (nextStatus == SprintStatus.COMPLETED && progress(sprint).remainingTasks() > 0) {
            throw new DomainException(HttpStatus.CONFLICT, "Complete all tasks in the sprint before completing it.");
        }
        sprint.changeStatus(nextStatus);
        notifyProject(project, actor, sprint, "SPRINT_" + nextStatus.name(),
                "Sprint " + nextStatus.name().toLowerCase(),
                actor.getFullName() + " " + nextStatus.name().toLowerCase() + " sprint: " + sprint.getName());
        return response(sprint);
    }

    @Transactional
    public void archive(UUID sprintId) {
        User actor = currentUser.require();
        Sprint sprint = findSprint(sprintId);
        requireManageProject(actor, sprint.getProject());
        sprintTasks.deleteBySprint_Id(sprintId);
        sprint.archive(actor);
        notifyProject(sprint.getProject(), actor, sprint, "SPRINT_ARCHIVED", "Sprint archived",
                actor.getFullName() + " archived sprint: " + sprint.getName());
    }

    @Transactional(readOnly = true)
    public SprintProgressResponse progress(UUID sprintId) {
        User actor = currentUser.require();
        Sprint sprint = findSprint(sprintId);
        requireProjectAccess(actor, sprint.getProject());
        return progress(sprint);
    }

    @Transactional(readOnly = true)
    public Page<WorkspaceTaskResponse> tasks(UUID sprintId, Pageable pageable) {
        if (pageable.getPageSize() > 100) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Page size cannot exceed 100.");
        }
        User actor = currentUser.require();
        Sprint sprint = findSprint(sprintId);
        requireProjectAccess(actor, sprint.getProject());
        List<WorkspaceTaskResponse> visible = sprintTasks
                .findBySprint_IdAndSprint_ArchivedAtIsNullOrderByTask_CreatedAtDesc(sprintId).stream()
                .map(item -> item.getTask())
                .filter(task -> task.getArchivedAt() == null)
                .filter(task -> actor.getRole() != Role.DEVELOPER
                        || task.getAssignee().getId().equals(actor.getId()))
                .map(task -> WorkspaceTaskResponse.from(task, sprint.getId(), sprint.getName()))
                .toList();
        int from = (int) Math.min(pageable.getOffset(), visible.size());
        int to = Math.min(from + pageable.getPageSize(), visible.size());
        return new PageImpl<>(visible.subList(from, to), pageable, visible.size());
    }

    @Transactional
    public SprintResponse addTask(UUID sprintId, UUID taskId) {
        User actor = currentUser.require();
        Sprint sprint = findSprint(sprintId);
        Project project = sprint.getProject();
        requireManageProject(actor, project);
        requireWritableProject(project);
        requireWritableSprint(sprint);
        ProjectTask task = tasks.findByIdAndArchivedAtIsNull(taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Task not found."));
        if (!task.getProject().getId().equals(project.getId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "The task must belong to the sprint's project.");
        }
        if (sprintTasks.existsByTask_Id(taskId)) {
            throw new DomainException(HttpStatus.CONFLICT, "The task already belongs to a sprint.");
        }
        sprintTasks.save(new SprintTask(sprint, task));
        notifyProject(project, actor, sprint, "SPRINT_TASK_ADDED", "Task added to sprint",
                actor.getFullName() + " added task \"" + task.getTitle() + "\" to " + sprint.getName() + ".");
        return response(sprint);
    }

    @Transactional
    public SprintResponse removeTask(UUID sprintId, UUID taskId) {
        User actor = currentUser.require();
        Sprint sprint = findSprint(sprintId);
        requireManageProject(actor, sprint.getProject());
        requireWritableSprint(sprint);
        SprintTask association = sprintTasks.findBySprint_IdAndTask_Id(sprintId, taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "The task is not in this sprint."));
        sprintTasks.delete(association);
        notifyProject(sprint.getProject(), actor, sprint, "SPRINT_TASK_REMOVED", "Task removed from sprint",
                actor.getFullName() + " removed task \"" + association.getTask().getTitle()
                        + "\" from " + sprint.getName() + ".");
        return response(sprint);
    }

    private SprintResponse response(Sprint sprint) {
        SprintProgressResponse progress = progress(sprint);
        return SprintResponse.from(sprint, progress.totalTasks(), progress.completedTasks());
    }

    private SprintProgressResponse progress(Sprint sprint) {
        List<SprintTask> associations = sprintTasks
                .findBySprint_IdAndSprint_ArchivedAtIsNullOrderByTask_CreatedAtDesc(sprint.getId()).stream()
                .filter(item -> item.getTask().getArchivedAt() == null)
                .toList();
        long completed = associations.stream()
                .filter(item -> item.getTask().getWorkflowStatus() == TaskWorkflowStatus.DONE).count();
        return progressCalculator.calculate(sprint.getId(), associations.size(), completed);
    }

    private Sprint findSprint(UUID id) {
        return sprints.findByIdAndArchivedAtIsNull(id)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Sprint not found."));
    }

    private boolean canRead(User actor, Project project) {
        if (project.getArchivedAt() != null) return false;
        if (actor.getRole() == Role.ADMIN) return true;
        if (actor.getRole() == Role.PROJECT_MANAGER) return project.getManager().getId().equals(actor.getId());
        return actor.getRole() == Role.DEVELOPER
                && members.existsByProjectIdAndUserId(project.getId(), actor.getId());
    }

    private void requireProjectAccess(User actor, Project project) {
        if (!canRead(actor, project)) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You do not have permission to access this sprint.");
        }
    }

    private void requireManageProject(User actor, Project project) {
        if (project.getArchivedAt() != null) {
            throw new DomainException(HttpStatus.NOT_FOUND, "Project not found.");
        }
        if (actor.getRole() != Role.PROJECT_MANAGER || !project.getManager().getId().equals(actor.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You can only manage sprints in your own projects.");
        }
        if (!project.isAcknowledged()) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Accept the project assignment before managing its sprints.");
        }
    }

    private void notifyProject(Project project, User actor, Sprint sprint, String eventType, String title, String message) {
        Map<UUID, User> recipients = new LinkedHashMap<>();
        recipients.put(project.getManager().getId(), project.getManager());
        members.findByProjectIdOrderByAddedAtAsc(project.getId()).stream()
                .map(ProjectMember::getUser).forEach(user -> recipients.put(user.getId(), user));
        recipients.values().stream().filter(user -> !user.getId().equals(actor.getId()))
                .forEach(user -> notifications.save(new Notification(user, actor, sprint, eventType, title, message)));
    }

    private static void requireWritableProject(Project project) {
        if (project.getWorkspaceStatus() == WorkspaceProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Sprints cannot be changed in a completed project.");
        }
    }

    private static void requireWritableSprint(Sprint sprint) {
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "A completed sprint cannot be changed.");
        }
    }

    private static void validateDates(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Sprint end date cannot be before its start date.");
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
