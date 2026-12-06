package com.neuroforge.nexus.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ProjectUpdateRequest(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Size(max = 4000) String description,
        @NotNull LocalDate startDate,
        @JsonAlias("deadline") @NotNull LocalDate expectedEndDate
) { }
