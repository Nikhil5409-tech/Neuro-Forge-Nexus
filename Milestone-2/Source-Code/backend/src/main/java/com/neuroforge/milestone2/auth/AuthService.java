package com.neuroforge.milestone2.auth;

import com.neuroforge.milestone2.auth.dto.AuthResponse;
import com.neuroforge.milestone2.auth.dto.LoginRequest;
import com.neuroforge.milestone2.auth.dto.RegisterRequest;
import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.security.JwtService;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import com.neuroforge.milestone2.user.UserRepository;
import com.neuroforge.milestone2.user.dto.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CurrentUser currentUser;

    public AuthService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            CurrentUser currentUser
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.currentUser = currentUser;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Administrator accounts cannot be created through public registration.");
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new DomainException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        User user = users.save(new User(
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                request.role(),
                AccountStatus.PENDING
        ));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new DomainException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect."));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        }
        if (user.getAccountStatus() != AccountStatus.APPROVED) {
            String message = user.getAccountStatus() == AccountStatus.PENDING
                    ? "Your account is awaiting administrator approval."
                    : user.getAccountStatus() == AccountStatus.SUSPENDED
                    ? "Your account has been suspended."
                    : "Your account request was rejected.";
            throw new DomainException(HttpStatus.FORBIDDEN, message);
        }
        return new AuthResponse(jwtService.issue(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse me() {
        return UserResponse.from(currentUser.require());
    }
}
