package com.neuroforge.nexus.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ProjectMemberRequest(@JsonAlias("developerId") @NotNull UUID userId) { }
