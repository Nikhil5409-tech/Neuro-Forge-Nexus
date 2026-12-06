package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.sprint.SprintStatus;
import jakarta.validation.constraints.NotNull;

public record SprintStatusRequest(@NotNull SprintStatus status) { }
