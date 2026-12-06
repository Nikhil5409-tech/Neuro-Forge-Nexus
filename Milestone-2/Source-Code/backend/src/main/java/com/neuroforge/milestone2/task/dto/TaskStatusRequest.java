package com.neuroforge.milestone2.task.dto;

import com.neuroforge.milestone2.task.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record TaskStatusRequest(@NotNull TaskStatus status) {
}
