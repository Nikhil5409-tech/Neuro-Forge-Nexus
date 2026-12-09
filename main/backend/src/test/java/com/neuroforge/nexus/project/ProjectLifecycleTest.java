package com.neuroforge.nexus.project;

import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectLifecycleTest {
    @Test
    void workspaceLifecycleDoesNotChangeTheExistingM1Status() {
        User manager = new User("Manager", "manager@example.test", "hash", Role.PROJECT_MANAGER,
                AccountStatus.APPROVED);
        User admin = new User("Administrator", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        Project project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(1),
                null, manager, admin);

        project.changeWorkspaceStatus(WorkspaceProjectStatus.ACTIVE);

        assertEquals(ProjectStatus.ASSIGNED, project.getStatus());
        assertEquals(WorkspaceProjectStatus.ACTIVE, project.getWorkspaceStatus());
    }

    @Test
    void allowsOnlyTheSupportedWorkspaceLifecycleTransitions() {
        assertTrue(WorkspaceProjectStatus.allowsTransition(
                WorkspaceProjectStatus.PLANNED, WorkspaceProjectStatus.ACTIVE));
        assertTrue(WorkspaceProjectStatus.allowsTransition(
                WorkspaceProjectStatus.ACTIVE, WorkspaceProjectStatus.COMPLETED));
        assertTrue(WorkspaceProjectStatus.allowsTransition(
                WorkspaceProjectStatus.COMPLETED, WorkspaceProjectStatus.ACTIVE));
        assertFalse(WorkspaceProjectStatus.allowsTransition(
                WorkspaceProjectStatus.PLANNED, WorkspaceProjectStatus.COMPLETED));
    }

    @Test
    void archivesWithActorAndTimestamp() {
        User manager = new User("Manager", "manager@example.test", "hash", Role.PROJECT_MANAGER,
                AccountStatus.APPROVED);
        User admin = new User("Administrator", "admin@example.test", "hash", Role.ADMIN, AccountStatus.APPROVED);
        Project project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(1),
                null, manager, admin);

        project.archive(admin);

        assertNotNull(project.getArchivedAt());
        assertEquals(admin, project.getArchivedBy());
    }
}
