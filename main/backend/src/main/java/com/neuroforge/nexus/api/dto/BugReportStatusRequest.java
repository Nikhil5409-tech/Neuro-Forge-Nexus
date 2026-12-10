package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.testing.BugReportStatus;
import jakarta.validation.constraints.NotNull;

public record BugReportStatusRequest(@NotNull BugReportStatus status) { }
