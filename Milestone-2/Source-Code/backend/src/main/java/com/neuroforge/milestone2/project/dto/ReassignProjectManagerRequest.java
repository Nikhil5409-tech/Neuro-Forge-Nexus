package com.neuroforge.milestone2.project.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReassignProjectManagerRequest(@NotNull UUID managerId) {
}
