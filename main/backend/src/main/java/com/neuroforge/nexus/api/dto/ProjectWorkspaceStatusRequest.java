package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.project.WorkspaceProjectStatus;
import jakarta.validation.constraints.NotNull;

public record ProjectWorkspaceStatusRequest(@NotNull WorkspaceProjectStatus status) { }
