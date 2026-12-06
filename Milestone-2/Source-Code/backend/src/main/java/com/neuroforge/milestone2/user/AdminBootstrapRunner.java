
package com.neuroforge.milestone2.user;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String fullName;
    private final boolean resetExistingPassword;

    public AdminBootstrapRunner(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin.email}") String email,
            @Value("${app.bootstrap.admin.password}") String password,
            @Value("${app.bootstrap.admin.full-name}") String fullName,
            @Value("${M2_BOOTSTRAP_ADMIN_RESET_EXISTING_PASSWORD:false}")
            boolean resetExistingPassword
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
        this.resetExistingPassword = resetExistingPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.length() < 12 || fullName.isBlank()) {
            throw new IllegalStateException(
                "Valid bootstrap email, password (12+ characters), and name are required."
            );
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        var existing = users.findByEmailIgnoreCase(normalizedEmail);

        if (existing.isPresent()) {
            User user = existing.get();

            if (user.getRole() == Role.ADMIN
                    && user.getAccountStatus() == AccountStatus.APPROVED) {

                if (resetExistingPassword) {
                    user.setPasswordHash(passwordEncoder.encode(password));
                    users.save(user);
                    System.out.println("Existing administrator password reset successfully.");
                }

                return;
            }

            throw new IllegalStateException(
                "Bootstrap administrator email is already used by a non-administrator account."
            );
        }

        users.save(new User(
                fullName.trim(),
                normalizedEmail,
                passwordEncoder.encode(password),
                Role.ADMIN,
                AccountStatus.APPROVED
        ));
    }
}
