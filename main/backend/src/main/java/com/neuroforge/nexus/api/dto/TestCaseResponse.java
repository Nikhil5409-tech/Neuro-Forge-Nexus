package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.testing.TestCase;
import com.neuroforge.nexus.testing.TestCasePriority;

import java.time.Instant;
import java.util.UUID;

public record TestCaseResponse(
        UUID id,
        UUID projectId,
        String projectName,
        UUID taskId,
        String taskTitle,
        UUID assignedDeveloperId,
        String assignedDeveloperName,
        String title,
        String description,
        String preconditions,
        String testSteps,
        String expectedResult,
        TestCasePriority priority,
        UUID createdById,
        String createdByName,
        Instant createdAt,
        Instant updatedAt
) {
    public static TestCaseResponse from(TestCase testCase) {
        return new TestCaseResponse(
                testCase.getId(),
                testCase.getProject().getId(),
                testCase.getProject().getName(),
                testCase.getTask() == null ? null : testCase.getTask().getId(),
                testCase.getTask() == null ? null : testCase.getTask().getTitle(),
                testCase.getAssignedDeveloper() == null ? null : testCase.getAssignedDeveloper().getId(),
                testCase.getAssignedDeveloper() == null ? null : testCase.getAssignedDeveloper().getFullName(),
                testCase.getTitle(),
                testCase.getDescription(),
                testCase.getPreconditions(),
                testCase.getTestSteps(),
                testCase.getExpectedResult(),
                testCase.getPriority(),
                testCase.getCreatedBy().getId(),
                testCase.getCreatedBy().getFullName(),
                testCase.getCreatedAt(),
                testCase.getUpdatedAt()
        );
    }
}
