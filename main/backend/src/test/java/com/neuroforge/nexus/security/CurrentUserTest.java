package com.neuroforge.nexus.security;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CurrentUserTest {
    private final UserRepository users = mock(UserRepository.class);
    private final CurrentUser currentUser = new CurrentUser(users);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsAccountsThatAreNotApproved() {
        for (AccountStatus status : List.of(AccountStatus.PENDING, AccountStatus.REJECTED, AccountStatus.SUSPENDED)) {
            String email = status.name().toLowerCase() + "@example.test";
            User user = new User("Unapproved user", email, "hash", Role.DEVELOPER, status);
            authenticate(email);
            when(users.findByEmail(email)).thenReturn(Optional.of(user));

            DomainException exception = assertThrows(DomainException.class, currentUser::require);
            assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void permitsApprovedAdministrators() {
        User admin = new User("Administrator", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        authenticate(admin.getEmail());
        when(users.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));

        assertSame(admin, currentUser.require());
    }

    private static void authenticate(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null, java.util.List.of()));
    }
}
