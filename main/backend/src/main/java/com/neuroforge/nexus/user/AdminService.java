package com.neuroforge.nexus.user;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.UserResponse;
import com.neuroforge.nexus.notification.Notification;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.project.ProjectMemberRepository;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.project.WorkspaceProjectStatus;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.task.ProjectTaskRepository;
import com.neuroforge.nexus.task.TaskWorkflowStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AdminService {
    private final UserRepository users;
    private final NotificationRepository notifications;
    private final CurrentUser currentUser;
    private final ProjectRepository projects;
    private final ProjectMemberRepository projectMembers;
    private final ProjectTaskRepository tasks;

    public AdminService(
            UserRepository users,
            NotificationRepository notifications,
            CurrentUser currentUser,
            ProjectRepository projects,
            ProjectMemberRepository projectMembers,
            ProjectTaskRepository tasks
    ) {
        this.users = users;
        this.notifications = notifications;
        this.currentUser = currentUser;
        this.projects = projects;
        this.projectMembers = projectMembers;
        this.tasks = tasks;
    }

    @Transactional(readOnly = true)
    public List<User> allUsers() {
        return users.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public UserResponse review(UUID userId, AccountStatus status) {
        if (status == AccountStatus.PENDING) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "An account must be approved or rejected.");
        }
        User user = users.findById(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getRole() == Role.ADMIN) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Administrator accounts cannot be reviewed here.");
        }
        if (user.getStatus() == AccountStatus.PENDING
                && status != AccountStatus.APPROVED
                && status != AccountStatus.REJECTED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Pending accounts can only be approved or rejected.");
        }
        if (user.getStatus() == AccountStatus.APPROVED && status == AccountStatus.SUSPENDED) {
            user.setStatus(AccountStatus.SUSPENDED);
            return UserResponse.from(user);
        }
        if (user.getStatus() != AccountStatus.PENDING) {
            throw new DomainException(HttpStatus.CONFLICT, "This account has already been reviewed.");
        }
        user.setStatus(status);
        String message = status == AccountStatus.APPROVED
                ? "Your account is approved. You can now sign in to NeuroForge Nexus."
                : "Your account request was declined. Contact your workspace administrator for details.";
        notifications.save(new Notification(user, currentUser.require(), "Account " + status.name().toLowerCase(), message));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<User> approvedDevelopers() {
        return users.findByRoleAndStatusOrderByFullNameAsc(Role.DEVELOPER, AccountStatus.APPROVED);
    }

    @Transactional(readOnly = true)
    public List<User> approvedTesters() {
        return users.findByRoleAndStatusOrderByFullNameAsc(Role.TESTER, AccountStatus.APPROVED);
    }

    @Transactional(readOnly = true)
    public List<User> approvedDevOpsEngineers() {
        return users.findByRoleAndStatusOrderByFullNameAsc(Role.DEVOPS_ENGINEER, AccountStatus.APPROVED);
    }

    @Transactional
    public UserResponse updateRole(UUID userId, Role role) {
        User actor = currentUser.require();
        if (actor.getRole() != Role.ADMIN) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Only administrators can change user roles.");
        }
        if (role == Role.ADMIN) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Administrator privileges cannot be assigned here.");
        }
        User user = users.findById(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getRole() == Role.ADMIN) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Administrator roles cannot be changed here.");
        }
        if (user.getRole() == role) return UserResponse.from(user);
        if (projects.existsByManager_IdAndArchivedAtIsNullAndWorkspaceStatusNot(
                userId, WorkspaceProjectStatus.COMPLETED)
                || projectMembers.existsByUser_IdAndProject_ArchivedAtIsNullAndProject_WorkspaceStatusNot(
                        userId, WorkspaceProjectStatus.COMPLETED)
                || tasks.existsByAssignee_IdAndArchivedAtIsNullAndProject_ArchivedAtIsNullAndWorkflowStatusNot(
                        userId, TaskWorkflowStatus.DONE)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Resolve active project assignments, memberships, and unfinished tasks before changing this role.");
        }
        user.setRole(role);
        notifications.save(new Notification(user, actor, "USER_ROLE_CHANGED", "Workspace role updated",
                "An administrator changed your workspace role to " + role.name().replace('_', ' ').toLowerCase() + "."));
        return UserResponse.from(user);
    }
}
