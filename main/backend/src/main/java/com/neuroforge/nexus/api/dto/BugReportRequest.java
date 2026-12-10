package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.testing.BugReportSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record BugReportRequest(
        @NotNull UUID testCaseId,
        @NotNull UUID executionId,
        @NotBlank @Size(max = 180) String title,
        @NotBlank @Size(max = 4000) String description,
        @NotNull BugReportSeverity severity
) { }
