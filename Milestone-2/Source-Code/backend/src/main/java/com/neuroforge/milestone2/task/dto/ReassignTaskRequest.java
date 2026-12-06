package com.neuroforge.milestone2.task.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReassignTaskRequest(@NotNull UUID developerId) {
}
