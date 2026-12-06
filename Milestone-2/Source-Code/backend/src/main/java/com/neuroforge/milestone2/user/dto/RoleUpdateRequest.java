package com.neuroforge.milestone2.user.dto;

import com.neuroforge.milestone2.user.Role;
import jakarta.validation.constraints.NotNull;

public record RoleUpdateRequest(@NotNull Role role) {
}
