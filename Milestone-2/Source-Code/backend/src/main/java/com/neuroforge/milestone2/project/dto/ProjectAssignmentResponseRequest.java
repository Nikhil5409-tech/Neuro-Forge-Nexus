package com.neuroforge.milestone2.project.dto;

import jakarta.validation.constraints.NotNull;

public record ProjectAssignmentResponseRequest(@NotNull Decision decision) {
    public enum Decision { ACCEPTED, DECLINED }
}
