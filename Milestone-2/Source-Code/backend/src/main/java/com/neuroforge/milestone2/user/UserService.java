package com.neuroforge.milestone2.user;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.project.ProjectAssignmentRepository;
import com.neuroforge.milestone2.project.ProjectMemberRepository;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.task.TaskRepository;
import com.neuroforge.milestone2.task.TaskStatus;
import com.neuroforge.milestone2.user.dto.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class UserService {
    private final UserRepository users;
    private final UserApprovalRepository approvals;
    private final ProjectAssignmentRepository assignments;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;
    private final CurrentUser currentUser;

    public UserService(
            UserRepository users,
            UserApprovalRepository approvals,
            ProjectAssignmentRepository assignments,
            ProjectMemberRepository members,
            TaskRepository tasks,
            CurrentUser currentUser
    ) {
        this.users = users;
        this.approvals = approvals;
        this.assignments = assignments;
        this.members = members;
        this.tasks = tasks;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> allUsers() {
        requireAdmin();
        return users.findAllByOrderByCreatedAtDesc().stream().map(UserResponse::from).toList();
    }

    @Transactional
    public UserResponse updateStatus(UUID userId, AccountStatus status, String note) {
        User admin = requireAdmin();
        if (status == null) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an allowed account status.");
        }
        ApprovalDecision decision = switch (status) {
            case APPROVED -> ApprovalDecision.APPROVED;
            case REJECTED -> ApprovalDecision.REJECTED;
            case SUSPENDED -> ApprovalDecision.SUSPENDED;
            case PENDING -> throw new DomainException(
                    HttpStatus.BAD_REQUEST, "Choose an allowed account status.");
        };
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getRole() == Role.ADMIN) {
            throw new DomainException(HttpStatus.CONFLICT, "The bootstrap administrator cannot be changed through this endpoint.");
        }
        if (user.getAccountStatus() == AccountStatus.PENDING
                && status != AccountStatus.APPROVED && status != AccountStatus.REJECTED) {
            throw new DomainException(HttpStatus.CONFLICT, "Pending accounts can only be approved or rejected.");
        }
        if (user.getAccountStatus() == AccountStatus.REJECTED && status == AccountStatus.SUSPENDED) {
            throw new DomainException(HttpStatus.CONFLICT, "Rejected accounts cannot be suspended.");
        }
        user.setAccountStatus(status);
        approvals.save(new UserApproval(user, decision, admin, note));
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse updateRole(UUID userId, Role role) {
        requireAdmin();
        if (role == Role.ADMIN) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Admin role can only be assigned through secure bootstrap.");
        }
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getRole() == Role.ADMIN) {
            throw new DomainException(HttpStatus.CONFLICT, "The bootstrap administrator role cannot be changed here.");
        }
        if (role == user.getRole()) {
            return UserResponse.from(user);
        }
        if (user.getRole() == Role.PROJECT_MANAGER && assignments.existsByManager_IdAndProject_ArchivedAtIsNull(userId)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Transfer or archive this user's project assignments before changing their role.");
        }
        if (user.getRole() == Role.DEVELOPER
                && (members.existsByUser_IdAndProject_ArchivedAtIsNull(userId)
                || tasks.existsByAssignee_IdAndArchivedAtIsNullAndProject_ArchivedAtIsNullAndStatusNot(
                        userId, TaskStatus.DONE))) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Remove this user's project memberships and reassign unfinished tasks before changing their role.");
        }
        user.setRole(role);
        return UserResponse.from(user);
    }

    private User requireAdmin() {
        User actor = currentUser.require();
        if (actor.getRole() != Role.ADMIN || actor.getAccountStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Administrator access is required.");
        }
        return actor;
    }
}
