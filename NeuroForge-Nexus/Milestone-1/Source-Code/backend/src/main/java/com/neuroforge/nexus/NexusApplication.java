package com.neuroforge.nexus;

import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;

@SpringBootApplication
public class NexusApplication implements CommandLineRunner {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Value("${app.admin.full-name:Workspace Administrator}")
    private String adminName;

    public NexusApplication(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public static void main(String[] args) {
        SpringApplication.run(NexusApplication.class, args);
    }

    @Override
    public void run(String... args) {
        if (!StringUtils.hasText(adminEmail) && !StringUtils.hasText(adminPassword)) {
            return;
        }
        if (!StringUtils.hasText(adminEmail) || !StringUtils.hasText(adminPassword) || adminPassword.length() < 12) {
            throw new IllegalStateException("Configure both NEUROFORGE_ADMIN_EMAIL and a 12+ character NEUROFORGE_ADMIN_PASSWORD.");
        }
        String normalizedEmail = adminEmail.trim().toLowerCase();
        if (users.findByEmail(normalizedEmail).isEmpty()) {
            users.save(new User(adminName, normalizedEmail, passwordEncoder.encode(adminPassword), Role.ADMIN, AccountStatus.APPROVED));
        }
    }
}
