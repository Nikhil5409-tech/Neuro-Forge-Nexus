package com.neuroforge.nexus.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;
import java.util.UUID;

public record ProjectRequest(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Size(max = 4000) String description,
        @NotNull LocalDate startDate,
        @JsonAlias("expectedEndDate")
        @NotNull LocalDate deadline,
        @NotNull UUID managerId
) {
    @AssertTrue(message = "The deadline cannot be before the start date.")
    public boolean isValidDateRange() {
        return startDate == null || deadline == null || !deadline.isBefore(startDate);
    }
}
