package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.task.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import com.fasterxml.jackson.annotation.JsonAlias;

import java.time.LocalDate;
import java.util.UUID;

public record TaskRequest(
        @NotNull UUID projectId,
        @NotBlank @Size(max = 160) String title,
        @NotBlank @Size(max = 4000) String description,
        @JsonAlias("developerId")
        @NotNull UUID assigneeId,
        @NotNull Priority priority,
        @JsonAlias("dueDate")
        @NotNull LocalDate deadline,
        LocalDate startDate,
        @NotNull @Min(1) @Max(10) Integer storyPoints
) { }
