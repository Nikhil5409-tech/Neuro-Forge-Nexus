package com.neuroforge.milestone2.sprint.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record CreateSprintRequest(
        @NotNull UUID projectId,
        @NotBlank @Size(max = 140) String name,
        @Size(max = 1000) String goal,
        @Size(max = 4000) String description,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate
) {
}
