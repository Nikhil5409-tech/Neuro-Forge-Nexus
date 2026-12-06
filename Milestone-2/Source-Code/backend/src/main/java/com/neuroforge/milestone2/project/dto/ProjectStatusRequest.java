package com.neuroforge.milestone2.project.dto;

import com.neuroforge.milestone2.project.ProjectStatus;
import jakarta.validation.constraints.NotNull;

public record ProjectStatusRequest(@NotNull ProjectStatus status) {
}
