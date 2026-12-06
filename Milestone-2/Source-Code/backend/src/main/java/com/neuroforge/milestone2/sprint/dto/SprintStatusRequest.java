package com.neuroforge.milestone2.sprint.dto;

import com.neuroforge.milestone2.sprint.SprintStatus;
import jakarta.validation.constraints.NotNull;

public record SprintStatusRequest(@NotNull SprintStatus status) {
}
