package com.neuroforge.milestone2.project.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AddProjectMemberRequest(@NotNull UUID userId) {
}
