package com.neuroforge.nexus.security;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public User require() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof String email)) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        User user = users.findByEmail(email)
                .orElseThrow(() -> new DomainException(HttpStatus.UNAUTHORIZED, "Account no longer exists."));
        if (user.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Account is not approved.");
        }
        return user;
    }
}
