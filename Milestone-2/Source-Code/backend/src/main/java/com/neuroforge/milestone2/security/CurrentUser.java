package com.neuroforge.milestone2.security;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.User;
import com.neuroforge.milestone2.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public User require() {
        Object principal = SecurityContextHolder.getContext().getAuthentication() == null
                ? null
                : SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (!(principal instanceof String email)) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new DomainException(HttpStatus.UNAUTHORIZED, "Authentication required."));
    }

    public User requireApproved() {
        User user = require();
        if (user.getAccountStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.FORBIDDEN, "An approved account is required.");
        }
        return user;
    }
}
