package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.testing.TestExecution;
import com.neuroforge.nexus.testing.TestExecutionStatus;
import java.time.Instant;
import java.util.UUID;

public record TestExecutionResponse(UUID id, UUID testCaseId, String testCaseTitle, UUID executedById,
                                    String executedByName, TestExecutionStatus status, String actualResult,
                                    String notes, Instant executedAt) {
    public static TestExecutionResponse from(TestExecution execution) {
        return new TestExecutionResponse(execution.getId(), execution.getTestCase().getId(),
                execution.getTestCase().getTitle(), execution.getExecutedBy().getId(),
                execution.getExecutedBy().getFullName(), execution.getStatus(), execution.getActualResult(),
                execution.getNotes(), execution.getExecutedAt());
    }
}
