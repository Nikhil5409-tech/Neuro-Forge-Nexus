package com.neuroforge.nexus.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ProjectManagerRequest(@NotNull UUID managerId) { }
