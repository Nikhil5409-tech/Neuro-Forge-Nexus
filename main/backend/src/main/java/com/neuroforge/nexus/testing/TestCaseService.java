package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.TestCaseRequest;
import com.neuroforge.nexus.api.dto.TestCaseResponse;
import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.project.ProjectMemberRepository;
import com.neuroforge.nexus.project.ProjectTesterAssignmentRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TestCaseService {
    private final TestCaseRepository testCases;
    private final ProjectRepository projects;
    private final ProjectTesterAssignmentRepository testerAssignments;
    private final ProjectMemberRepository projectMembers;
    private final CurrentUser currentUser;

    public TestCaseService(TestCaseRepository testCases, ProjectRepository projects,
                           ProjectTesterAssignmentRepository testerAssignments, ProjectMemberRepository projectMembers,
                           CurrentUser currentUser) {
        this.testCases = testCases;
        this.projects = projects;
        this.testerAssignments = testerAssignments;
        this.projectMembers = projectMembers;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<TestCaseResponse> list(UUID projectId) {
        User actor = currentUser.require();
        Project project = activeProject(projectId);
        requireViewAccess(actor, project);
        return testCases.findByProjectIdAndArchivedAtIsNullOrderByCreatedAtDesc(projectId)
                .stream().map(TestCaseResponse::from).toList();
    }

    @Transactional
    public TestCaseResponse create(TestCaseRequest request) {
        User actor = currentUser.require();
        Project project = activeProject(request.projectId());
        requireManageAccess(actor, project);
        TestCase testCase = testCases.save(new TestCase(
                project, request.title().trim(), request.description().trim(),
                normalize(request.preconditions()), request.testSteps().trim(),
                request.expectedResult().trim(), request.priority(), actor
        ));
        return TestCaseResponse.from(testCase);
    }

    @Transactional
    public TestCaseResponse update(UUID testCaseId, TestCaseRequest request) {
        User actor = currentUser.require();
        TestCase testCase = findActive(testCaseId);
        if (!testCase.getProject().getId().equals(request.projectId())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "A test case cannot be moved to another project.");
        }
        requireManageAccess(actor, testCase.getProject());
        testCase.update(request.title().trim(), request.description().trim(),
                normalize(request.preconditions()), request.testSteps().trim(),
                request.expectedResult().trim(), request.priority());
        return TestCaseResponse.from(testCase);
    }

    @Transactional
    public void archive(UUID testCaseId) {
        User actor = currentUser.require();
        TestCase testCase = findActive(testCaseId);
        requireManageAccess(actor, testCase.getProject());
        testCase.archive();
    }

    private Project activeProject(UUID projectId) {
        return projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private TestCase findActive(UUID testCaseId) {
        return testCases.findByIdAndArchivedAtIsNull(testCaseId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Test case not found."));
    }

    private void requireViewAccess(User actor, Project project) {
        boolean allowed = switch (actor.getRole()) {
            case ADMIN -> true;
            case PROJECT_MANAGER -> project.getManager().getId().equals(actor.getId());
            case TESTER -> testerAssignments.existsByProjectIdAndUserId(project.getId(), actor.getId());
            case DEVELOPER -> projectMembers.existsByProjectIdAndUserId(project.getId(), actor.getId());
            default -> false;
        };
        if (!allowed) throw new DomainException(HttpStatus.FORBIDDEN, "You cannot access test cases for this project.");
    }

    private void requireManageAccess(User actor, Project project) {
        boolean allowed = actor.getRole() == Role.ADMIN
                || (actor.getRole() == Role.TESTER
                && testerAssignments.existsByProjectIdAndUserId(project.getId(), actor.getId()));
        if (!allowed) throw new DomainException(HttpStatus.FORBIDDEN,
                "Only an admin or a tester assigned to this project can manage test cases.");
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
