package com.neuroforge.milestone2.security;

import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {
    @Test
    void issuesVerifiableTokenForUser() {
        JwtService service = new JwtService("0123456789abcdef0123456789abcdef", 60_000);
        User user = new User("Test User", "user@example.test", "hash", Role.DEVELOPER, AccountStatus.APPROVED);

        String token = service.issue(user);

        assertEquals("user@example.test", service.parse(token).getSubject());
        assertEquals("DEVELOPER", service.parse(token).get("role", String.class));
    }

    @Test
    void rejectsWeakSecretAndNonPositiveLifetime() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short", 60_000));
        assertThrows(IllegalStateException.class, () ->
                new JwtService("0123456789abcdef0123456789abcdef", 0));
    }
}
