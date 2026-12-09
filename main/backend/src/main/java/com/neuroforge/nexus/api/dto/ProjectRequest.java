package com.neuroforge.nexus.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;
import java.util.UUID;

public record ProjectRequest(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Size(max = 4000) String description,
        @NotNull LocalDate startDate,
        @JsonAlias("expectedEndDate")
        @NotNull LocalDate deadline,
        @NotNull UUID managerId,
        @NotBlank @Size(max = 1000) @Pattern(regexp = "^https://github\\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/?$", message = "Enter a valid GitHub repository URL.") String repositoryUrl
) {
    @AssertTrue(message = "The deadline cannot be before the start date.")
    public boolean isValidDateRange() {
        return startDate == null || deadline == null || !deadline.isBefore(startDate);
    }
}
