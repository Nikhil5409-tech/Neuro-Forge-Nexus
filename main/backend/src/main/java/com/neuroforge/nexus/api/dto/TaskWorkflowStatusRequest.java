package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.task.TaskWorkflowStatus;
import jakarta.validation.constraints.NotNull;

public record TaskWorkflowStatusRequest(@NotNull TaskWorkflowStatus status) { }
