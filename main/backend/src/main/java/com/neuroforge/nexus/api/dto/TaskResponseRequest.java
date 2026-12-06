package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.task.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record TaskResponseRequest(@NotNull TaskStatus status) { }
