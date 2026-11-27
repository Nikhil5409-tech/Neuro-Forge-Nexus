package com.neuroforge.nexus.task;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.TaskRequest;
import com.neuroforge.nexus.api.dto.TaskResponse;
import com.neuroforge.nexus.notification.Notification;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TaskService {
    private final ProjectTaskRepository tasks;
    private final ProjectRepository projects;
    private final UserRepository users;
    private final NotificationRepository notifications;
    private final CurrentUser currentUser;

    public TaskService(
            ProjectTaskRepository tasks,
            ProjectRepository projects,
            UserRepository users,
            NotificationRepository notifications,
            CurrentUser currentUser
    ) {
        this.tasks = tasks;
        this.projects = projects;
        this.users = users;
        this.notifications = notifications;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> visibleTasks() {
        User user = currentUser.require();
        List<ProjectTask> visible = switch (user.getRole()) {
            case ADMIN -> tasks.findAllByOrderByCreatedAtDesc();
            case PROJECT_MANAGER -> tasks.findByProject_Manager_IdOrderByCreatedAtDesc(user.getId());
            case DEVELOPER -> tasks.findByAssigneeIdOrderByCreatedAtDesc(user.getId());
            case TESTER, DEVOPS_ENGINEER -> List.of();
        };
        return visible.stream().map(TaskResponse::from).toList();
    }

    @Transactional
    public TaskResponse create(TaskRequest request) {
        User manager = currentUser.require();
        Project project = projects.findById(request.projectId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        if (!project.getManager().getId().equals(manager.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You can only assign tasks within your own projects.");
        }
        if (!project.isAcknowledged()) {
            throw new DomainException(HttpStatus.CONFLICT, "Acknowledge this project before assigning tasks.");
        }
        if (request.deadline().isBefore(project.getStartDate()) || request.deadline().isAfter(project.getDeadline())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "The task deadline must fall within the project dates.");
        }
        User developer = users.findById(request.assigneeId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Developer not found."));
        if (developer.getRole() != Role.DEVELOPER || developer.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved developer.");
        }
        ProjectTask task = tasks.save(new ProjectTask(
                request.title().trim(),
                request.description().trim(),
                request.priority(),
                request.deadline(),
                project,
                developer,
                manager
        ));
        notifications.save(new Notification(
                developer,
                manager,
                "A new task is yours",
                manager.getFullName() + " assigned “" + task.getTitle() + "” in " + project.getName() + "."
        ));
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse respond(UUID taskId, TaskStatus status) {
        if (status != TaskStatus.ACCEPTED && status != TaskStatus.REJECTED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "A task response must be accepted or rejected.");
        }
        User developer = currentUser.require();
        ProjectTask task = tasks.findById(taskId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Task not found."));
        if (!task.getAssignee().getId().equals(developer.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You can only respond to tasks assigned to you.");
        }
        if (task.getStatus() != TaskStatus.ASSIGNED) {
            throw new DomainException(HttpStatus.CONFLICT, "This task has already received a response.");
        }
        task.respond(status);
        if (status == TaskStatus.ACCEPTED) task.getProject().markInProgress();
        String responseText = status == TaskStatus.ACCEPTED ? "accepted" : "declined";
        notifications.save(new Notification(
                task.getCreatedBy(),
                developer,
                "Task " + responseText,
                developer.getFullName() + " " + responseText + " “" + task.getTitle() + "”."
        ));
        return TaskResponse.from(task);
    }
}
