package com.neuroforge.nexus.user;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.UserResponse;
import com.neuroforge.nexus.notification.Notification;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.security.CurrentUser;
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

    public AdminService(UserRepository users, NotificationRepository notifications, CurrentUser currentUser) {
        this.users = users;
        this.notifications = notifications;
        this.currentUser = currentUser;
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
}
