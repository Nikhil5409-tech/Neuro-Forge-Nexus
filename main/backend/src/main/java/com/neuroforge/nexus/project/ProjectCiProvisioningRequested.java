package com.neuroforge.nexus.project;

import java.util.UUID;

public record ProjectCiProvisioningRequested(
        UUID projectId,
        String repositoryUrl
) { }
