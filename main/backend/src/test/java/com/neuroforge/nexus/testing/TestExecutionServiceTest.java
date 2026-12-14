package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.TestExecutionRequest;
import com.neuroforge.nexus.api.dto.TestExecutionResponse;
import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TestExecutionServiceTest {
    @Mock private TestCaseRepository testCases;
    @Mock private TestExecutionRepository executions;
    @Mock private TestingAccessService access;
    @Mock private TestCase testCase;
    @Mock private Project project;
    @Mock private User actor;
    @Mock private TestExecution savedExecution;

    private TestExecutionService service;
    private final UUID testCaseId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new TestExecutionService(testCases, executions, access);
        when(testCase.getProject()).thenReturn(project);
        when(testCase.getAssignedDeveloper()).thenReturn(null);
        when(testCase.getId()).thenReturn(testCaseId);
        when(testCase.getTitle()).thenReturn("Login validation");
        when(access.requireUser()).thenReturn(actor);
        when(testCases.findByIdAndArchivedAtIsNull(testCaseId)).thenReturn(Optional.of(testCase));
    }

    @Test
    void createsExecutionAfterAuthorizationAndNormalizesText() {
        UUID executionId = UUID.randomUUID();
        Instant executedAt = Instant.parse("2026-12-14T10:00:00Z");
        when(executions.save(any(TestExecution.class))).thenReturn(savedExecution);
        when(savedExecution.getId()).thenReturn(executionId);
        when(savedExecution.getTestCase()).thenReturn(testCase);
        when(savedExecution.getExecutedBy()).thenReturn(actor);
        when(savedExecution.getStatus()).thenReturn(TestExecutionStatus.PASS);
        when(savedExecution.getActualResult()).thenReturn("Login succeeded");
        when(savedExecution.getNotes()).thenReturn("Verified on Chrome");
        when(savedExecution.getExecutedAt()).thenReturn(executedAt);
        when(actor.getId()).thenReturn(UUID.randomUUID());
        when(actor.getFullName()).thenReturn("Assigned Tester");

        TestExecutionResponse response = service.create(new TestExecutionRequest(
                testCaseId, TestExecutionStatus.PASS, "  Login succeeded  ", "  Verified on Chrome  "));

        ArgumentCaptor<TestExecution> captor = ArgumentCaptor.forClass(TestExecution.class);
        verify(access).requireTester(actor, project);
        verify(executions).save(captor.capture());
        assertThat(captor.getValue().getActualResult()).isEqualTo("Login succeeded");
        assertThat(captor.getValue().getNotes()).isEqualTo("Verified on Chrome");
        assertThat(response.id()).isEqualTo(executionId);
        assertThat(response.testCaseId()).isEqualTo(testCaseId);
        assertThat(response.status()).isEqualTo(TestExecutionStatus.PASS);
    }

    @Test
    void rejectsExecutionWhenAuthorizationFails() {
        doThrow(new DomainException(org.springframework.http.HttpStatus.FORBIDDEN,
                "Only an assigned Tester or Admin can perform this action."))
                .when(access).requireTester(actor, project);

        assertThatThrownBy(() -> service.create(new TestExecutionRequest(
                testCaseId, TestExecutionStatus.FAIL, "Observed failure", null)))
                .isInstanceOf(DomainException.class);

        verify(executions, never()).save(any(TestExecution.class));
    }

    @Test
    void listsHistoryOnlyAfterViewAuthorization() {
        when(executions.findByTestCaseIdOrderByExecutedAtDesc(testCaseId))
                .thenReturn(List.of(savedExecution));
        when(savedExecution.getId()).thenReturn(UUID.randomUUID());
        when(savedExecution.getTestCase()).thenReturn(testCase);
        when(savedExecution.getExecutedBy()).thenReturn(actor);
        when(savedExecution.getStatus()).thenReturn(TestExecutionStatus.BLOCKED);
        when(savedExecution.getActualResult()).thenReturn("Environment unavailable");
        when(savedExecution.getNotes()).thenReturn(null);
        when(savedExecution.getExecutedAt()).thenReturn(Instant.parse("2026-12-14T10:00:00Z"));
        when(actor.getId()).thenReturn(UUID.randomUUID());
        when(actor.getFullName()).thenReturn("Assigned Tester");

        List<TestExecutionResponse> history = service.list(testCaseId);

        verify(access).requireView(actor, project, null);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).status()).isEqualTo(TestExecutionStatus.BLOCKED);
    }
}
