package com.neuroforge.nexus.auth;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.AuthResponse;
import com.neuroforge.nexus.api.dto.LoginRequest;
import com.neuroforge.nexus.api.dto.RegisterRequest;
import com.neuroforge.nexus.api.dto.UserResponse;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.security.JwtService;
import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.Skill;
import com.neuroforge.nexus.user.SkillRepository;
import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository users;
    private final SkillRepository skills;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CurrentUser currentUser;

    public AuthService(
            UserRepository users,
            SkillRepository skills,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            CurrentUser currentUser
    ) {
        this.users = users;
        this.skills = skills;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.currentUser = currentUser;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        Role role;
        try {
            role = Role.valueOf(request.role().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose a supported account role.");
        }
        if (role == Role.ADMIN) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Administrator accounts cannot be created through public registration.");
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.findByEmail(email).isPresent()) {
            throw new DomainException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        List<String> requestedSkills = request.skills() == null ? List.of() : request.skills();
        if (role != Role.DEVELOPER && !requestedSkills.isEmpty()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Technical skills can only be provided for developer accounts.");
        }
        if (role == Role.DEVELOPER && requestedSkills.stream().noneMatch(StringUtils::hasText)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Add at least one technical skill to your developer profile.");
        }
        User user = new User(
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                role,
                AccountStatus.PENDING
        );
        if (role == Role.DEVELOPER) {
            var userSkills = new LinkedHashSet<Skill>();
            for (String submittedName : requestedSkills) {
                if (!StringUtils.hasText(submittedName)) continue;
                String name = submittedName.trim();
                userSkills.add(skills.findByNameIgnoreCase(name).orElseGet(() -> skills.save(new Skill(name))));
            }
            user.setSkills(userSkills);
        }
        return UserResponse.from(users.save(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User user = users.findByEmail(email)
                .orElseThrow(() -> new DomainException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect."));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        }
        if (user.getStatus() != AccountStatus.APPROVED) {
            String message = user.getStatus() == AccountStatus.PENDING
                    ? "Your account is awaiting administrator approval."
                    : user.getStatus() == AccountStatus.SUSPENDED
                            ? "Your account has been suspended. Contact your workspace administrator."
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
