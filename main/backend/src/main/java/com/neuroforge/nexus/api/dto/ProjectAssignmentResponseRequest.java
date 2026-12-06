package com.neuroforge.nexus.api.dto;

import jakarta.validation.constraints.NotNull;

public record ProjectAssignmentResponseRequest(@NotNull Decision decision) {
    public enum Decision { ACCEPTED, DECLINED }
}
