package com.neuroforge.milestone2.task.dto;

import jakarta.validation.constraints.NotNull;

public record AssignmentResponseRequest(@NotNull Decision decision) {
    public enum Decision {
        ACCEPTED,
        DECLINED
    }
}
