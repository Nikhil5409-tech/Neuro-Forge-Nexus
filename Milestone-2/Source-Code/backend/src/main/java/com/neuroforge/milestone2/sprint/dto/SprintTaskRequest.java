package com.neuroforge.milestone2.sprint.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SprintTaskRequest(@NotNull UUID taskId) {
}
