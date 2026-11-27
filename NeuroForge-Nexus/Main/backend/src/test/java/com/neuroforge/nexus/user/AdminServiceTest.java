package com.neuroforge.nexus.user;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock
    private UserRepository users;

    @Mock
    private NotificationRepository notifications;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private AdminService adminService;

    @Test
    void suspendsAnApprovedNonAdminAccount() {
        UUID userId = UUID.randomUUID();
        User user = new User("Former teammate", "former@example.test", "hash", Role.DEVELOPER, AccountStatus.APPROVED);
        when(users.findById(userId)).thenReturn(Optional.of(user));

        var response = adminService.review(userId, AccountStatus.SUSPENDED);

        assertEquals(AccountStatus.SUSPENDED, user.getStatus());
        assertEquals("SUSPENDED", response.status());
        verifyNoInteractions(notifications, currentUser);
    }

    @Test
    void doesNotAllowSuspendingPendingAccounts() {
        UUID userId = UUID.randomUUID();
        User user = new User("New teammate", "new@example.test", "hash", Role.DEVELOPER, AccountStatus.PENDING);
        when(users.findById(userId)).thenReturn(Optional.of(user));

        assertThrows(DomainException.class, () -> adminService.review(userId, AccountStatus.SUSPENDED));

        assertEquals(AccountStatus.PENDING, user.getStatus());
        verifyNoInteractions(notifications, currentUser);
    }
}
