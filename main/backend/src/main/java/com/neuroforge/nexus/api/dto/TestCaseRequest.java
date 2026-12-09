package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.testing.TestCasePriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record TestCaseRequest(
        @NotNull UUID projectId,
        UUID taskId,
        @NotBlank @Size(max = 180) String title,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 4000) String preconditions,
        @NotBlank String testSteps,
        @NotBlank @Size(max = 4000) String expectedResult,
        @NotNull TestCasePriority priority
) { }
