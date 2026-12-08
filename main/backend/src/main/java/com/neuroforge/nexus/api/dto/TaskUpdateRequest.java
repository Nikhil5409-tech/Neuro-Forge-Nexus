package com.neuroforge.nexus.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.neuroforge.nexus.task.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;

import java.time.LocalDate;

public record TaskUpdateRequest(
        @NotBlank @Size(max = 160) String title,
        @NotBlank @Size(max = 4000) String description,
        @NotNull Priority priority,
        @NotNull LocalDate startDate,
        @JsonAlias("deadline") @NotNull LocalDate dueDate,
        @NotNull @Min(1) @Max(10) Integer storyPoints
) { }
