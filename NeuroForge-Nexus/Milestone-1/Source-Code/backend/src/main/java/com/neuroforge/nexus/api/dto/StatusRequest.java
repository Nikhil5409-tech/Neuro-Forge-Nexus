package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.user.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull AccountStatus status) { }
