package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.user.Role;
import jakarta.validation.constraints.NotNull;

public record RoleRequest(@NotNull Role role) { }
