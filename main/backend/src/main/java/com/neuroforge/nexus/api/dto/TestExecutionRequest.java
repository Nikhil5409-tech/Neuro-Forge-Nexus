package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.testing.TestExecutionStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record TestExecutionRequest(
        @NotNull UUID testCaseId,
        @NotNull TestExecutionStatus status,
        @NotBlank @Size(max = 4000) String actualResult,
        @Size(max = 4000) String notes
) { }
