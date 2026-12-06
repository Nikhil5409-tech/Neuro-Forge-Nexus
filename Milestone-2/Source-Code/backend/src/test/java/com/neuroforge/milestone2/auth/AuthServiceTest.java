package com.neuroforge.milestone2.auth;

import com.neuroforge.milestone2.auth.dto.RegisterRequest;
import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.security.JwtService;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import com.neuroforge.milestone2.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock private UserRepository users;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private CurrentUser currentUser;
    @InjectMocks private AuthService auth;

    @Test
    void registrationCreatesPendingAccountAndNeverAssignsAdmin() {
        User saved = new User("Test Developer", "dev@example.test", "encoded", Role.DEVELOPER, AccountStatus.PENDING);
        when(users.findByEmailIgnoreCase("dev@example.test")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("a-long-password")).thenReturn("encoded");
        when(users.save(any(User.class))).thenReturn(saved);

        var result = auth.register(new RegisterRequest(" Test Developer ", "DEV@example.test", "a-long-password", Role.DEVELOPER));

        assertEquals("PENDING", result.accountStatus());
        assertEquals("dev@example.test", result.email());
        verify(users).save(any(User.class));
    }

    @Test
    void publicRegistrationRejectsAdminBeforeSaving() {
        assertThrows(DomainException.class, () ->
                auth.register(new RegisterRequest("Admin", "admin@example.test", "a-long-password", Role.ADMIN)));
        verifyNoInteractions(users, passwordEncoder);
    }
}
