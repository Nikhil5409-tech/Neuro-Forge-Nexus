package com.neuroforge.nexus.project;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.ProjectRequest;
import com.neuroforge.nexus.api.dto.ProjectResponse;
import com.neuroforge.nexus.notification.Notification;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.task.ProjectTask;
import com.neuroforge.nexus.task.ProjectTaskRepository;
import com.neuroforge.nexus.task.TaskStatus;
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
public class ProjectService {
    private final ProjectRepository projects;
    private final ProjectTaskRepository tasks;
    private final UserRepository users;
    private final NotificationRepository notifications;
    private final CurrentUser currentUser;

    public ProjectService(
            ProjectRepository projects,
            ProjectTaskRepository tasks,
            UserRepository users,
            NotificationRepository notifications,
            CurrentUser currentUser
    ) {
        this.projects = projects;
        this.tasks = tasks;
        this.users = users;
        this.notifications = notifications;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> visibleProjects() {
        User user = currentUser.require();
        List<Project> visible = switch (user.getRole()) {
            case ADMIN -> projects.findAllByOrderByCreatedAtDesc();
            case PROJECT_MANAGER -> projects.findByManagerIdOrderByCreatedAtDesc(user.getId());
            case DEVELOPER -> tasks.findByAssigneeIdOrderByCreatedAtDesc(user.getId()).stream()
                    .map(ProjectTask::getProject).distinct().toList();
            case TESTER, DEVOPS_ENGINEER -> List.of();
        };
        return visible.stream().map(this::response).toList();
    }

    @Transactional
    public ProjectResponse create(ProjectRequest request) {
        if (request.deadline().isBefore(request.startDate())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "The deadline cannot be before the start date.");
        }
        User admin = currentUser.require();
        User manager = users.findById(request.managerId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project manager not found."));
        if (manager.getRole() != Role.PROJECT_MANAGER || manager.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved project manager.");
        }
        Project project = projects.save(new Project(
                request.name().trim(),
                request.description().trim(),
                request.startDate(),
                request.deadline(),
                manager,
                admin
        ));
        notifications.save(new Notification(
                manager,
                admin,
                "A project is ready for you",
                admin.getFullName() + " assigned “" + project.getName() + "” to you. Review it in your projects."
        ));
        return response(project);
    }

    @Transactional
    public ProjectResponse acknowledge(UUID projectId) {
        User manager = currentUser.require();
        Project project = projects.findById(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        if (!project.getManager().getId().equals(manager.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot acknowledge a project assigned to another manager.");
        }
        if (project.isAcknowledged()) {
            throw new DomainException(HttpStatus.CONFLICT, "This project has already been acknowledged.");
        }
        project.acknowledge();
        notifications.save(new Notification(
                project.getCreatedBy(),
                manager,
                "Project acknowledged",
                manager.getFullName() + " acknowledged “" + project.getName() + "”."
        ));
        return response(project);
    }

    private ProjectResponse response(Project project) {
        long count = tasks.countByProjectId(project.getId());
        long completed = tasks.countByProjectIdAndStatus(project.getId(), TaskStatus.COMPLETED);
        return ProjectResponse.from(project, count, completed);
    }
}
