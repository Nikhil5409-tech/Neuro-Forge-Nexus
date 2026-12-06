package com.neuroforge.milestone2.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateProjectRequest(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Size(max = 4000) String description,
        @NotNull LocalDate startDate,
        @NotNull LocalDate expectedEndDate
) {
}
