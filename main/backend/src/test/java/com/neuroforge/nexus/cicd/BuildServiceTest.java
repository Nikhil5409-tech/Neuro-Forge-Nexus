package com.neuroforge.nexus.cicd;

import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.project.ProjectDevOpsAssignment;
import com.neuroforge.nexus.project.ProjectDevOpsAssignmentRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BuildServiceTest {

    private BuildRepository builds;
    private ProjectDevOpsAssignmentRepository assignments;
    private CurrentUser currentUser;
    private BuildService service;

    @BeforeEach
    void setUp() {
        builds = mock(BuildRepository.class);
        assignments = mock(ProjectDevOpsAssignmentRepository.class);
        currentUser = mock(CurrentUser.class);
        service = new BuildService(builds, assignments, currentUser);
    }

    @Test
    void adminCanSeeAllBuildRecords() {
        User admin = mock(User.class);
        when(admin.getRole()).thenReturn(Role.ADMIN);
        when(currentUser.require()).thenReturn(admin);

        Build first = mock(Build.class);
        Build second = mock(Build.class);
        when(builds.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(first, second));

        assertEquals(List.of(first, second), service.getAllBuilds());
    }

    @Test
    void devopsEngineerOnlySeesBuildsForAssignedProjectRepositories() {
        UUID engineerId = UUID.randomUUID();
        User engineer = mock(User.class);
        when(engineer.getId()).thenReturn(engineerId);
        when(engineer.getRole()).thenReturn(Role.DEVOPS_ENGINEER);
        when(currentUser.require()).thenReturn(engineer);

        Project assignedProject = mock(Project.class);
        when(assignedProject.getArchivedAt()).thenReturn(null);
        when(assignedProject.getRepositoryUrl()).thenReturn("https://github.com/acme/mobile-app.git");
        ProjectDevOpsAssignment assignment = mock(ProjectDevOpsAssignment.class);
        when(assignment.getProject()).thenReturn(assignedProject);
        when(assignments.findByUserIdOrderByAssignedAtDesc(engineerId)).thenReturn(List.of(assignment));

        Build assignedBuild = mock(Build.class);
        when(assignedBuild.getRepository()).thenReturn("acme/mobile-app");
        Build unrelatedBuild = mock(Build.class);
        when(unrelatedBuild.getRepository()).thenReturn("other/backend");
        when(builds.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(assignedBuild, unrelatedBuild));

        assertEquals(List.of(assignedBuild), service.getAllBuilds());
    }
}
