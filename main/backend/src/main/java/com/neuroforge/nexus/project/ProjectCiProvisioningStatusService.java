package com.neuroforge.nexus.project;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProjectCiProvisioningStatusService {

    private final ProjectRepository projects;

    public ProjectCiProvisioningStatusService(ProjectRepository projects) {
        this.projects = projects;
    }

    @Transactional
    public void markPending(UUID projectId) {
        Project project = findProject(projectId);
        project.markCiProvisioningPending();
    }

    @Transactional
    public void markConfigured(UUID projectId) {
        Project project = findProject(projectId);
        project.markCiProvisioningConfigured();
    }

    @Transactional
    public void markFailed(UUID projectId) {
        Project project = findProject(projectId);
        project.markCiProvisioningFailed(
                "Automatic GitHub CI setup failed. Check GitHub App permissions and backend logs."
        );
    }

    private Project findProject(UUID projectId) {
        return projects.findById(projectId)
                .orElseThrow(() -> new EntityNotFoundException("Project not found"));
    }
}