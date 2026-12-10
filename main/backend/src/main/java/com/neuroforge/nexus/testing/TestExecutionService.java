package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.TestExecutionRequest;
import com.neuroforge.nexus.api.dto.TestExecutionResponse;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class TestExecutionService {
    private final TestCaseRepository testCases;
    private final TestExecutionRepository executions;
    private final ProjectRepository projects;
    private final TestingAccessService access;

    public TestExecutionService(TestCaseRepository testCases, TestExecutionRepository executions,
                                ProjectRepository projects, TestingAccessService access) {
        this.testCases = testCases;
        this.executions = executions;
        this.projects = projects;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<TestExecutionResponse> list(UUID testCaseId) {
        User actor = access.requireUser();
        TestCase testCase = testCases.findByIdAndArchivedAtIsNull(testCaseId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Test case not found."));
        access.requireView(actor, testCase.getProject(), testCase.getAssignedDeveloper());
        return executions.findByTestCaseIdOrderByExecutedAtDesc(testCaseId).stream()
                .map(TestExecutionResponse::from).toList();
    }

    @Transactional
    public TestExecutionResponse create(TestExecutionRequest request) {
        User actor = access.requireUser();
        TestCase testCase = testCases.findByIdAndArchivedAtIsNull(request.testCaseId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Test case not found."));
        access.requireTester(actor, testCase.getProject());
        TestExecution execution = executions.save(new TestExecution(testCase, actor, request.status(),
                request.actualResult().trim(), request.notes() == null || request.notes().isBlank() ? null : request.notes().trim()));
        return TestExecutionResponse.from(execution);
    }
}
