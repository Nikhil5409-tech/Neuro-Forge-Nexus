package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.testing.BugReport;
import com.neuroforge.nexus.testing.BugReportSeverity;
import com.neuroforge.nexus.testing.BugReportStatus;
import java.time.Instant;
import java.util.UUID;

public record BugReportResponse(UUID id, UUID projectId, String projectName, UUID testCaseId,
                                String testCaseTitle, UUID executionId, UUID reportedById,
                                String reportedByName, UUID assignedDeveloperId, String assignedDeveloperName,
                                String title, String description, BugReportSeverity severity,
                                BugReportStatus status, Instant createdAt, Instant updatedAt, Instant resolvedAt) {
    public static BugReportResponse from(BugReport bug) {
        return new BugReportResponse(bug.getId(), bug.getProject().getId(), bug.getProject().getName(),
                bug.getTestCase().getId(), bug.getTestCase().getTitle(), bug.getExecution().getId(),
                bug.getReportedBy().getId(), bug.getReportedBy().getFullName(),
                bug.getAssignedDeveloper() == null ? null : bug.getAssignedDeveloper().getId(),
                bug.getAssignedDeveloper() == null ? null : bug.getAssignedDeveloper().getFullName(),
                bug.getTitle(), bug.getDescription(), bug.getSeverity(), bug.getStatus(),
                bug.getCreatedAt(), bug.getUpdatedAt(), bug.getResolvedAt());
    }
}
