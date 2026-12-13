package com.neuroforge.nexus.project;

import com.neuroforge.nexus.cicd.GitHubRepositoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ProjectCiProvisioningListener {

    private static final Logger log =
            LoggerFactory.getLogger(ProjectCiProvisioningListener.class);

    private final GitHubRepositoryService github;
    private final ProjectCiProvisioningStatusService statusService;

    public ProjectCiProvisioningListener(
            GitHubRepositoryService github,
            ProjectCiProvisioningStatusService statusService
    ) {
        this.github = github;
        this.statusService = statusService;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true
    )
    public void provisionAfterProjectCommit(ProjectCiProvisioningRequested event) {
        try {
            statusService.markPending(event.projectId());
            github.provisionCi(event.repositoryUrl());
            statusService.markConfigured(event.projectId());
            log.info("GitHub CI configured for project {}", event.projectId());
        } catch (Exception exception) {
            statusService.markFailed(event.projectId());
            log.error(
                    "GitHub CI provisioning failed for project {}",
                    event.projectId(),
                    exception
            );
        }
    }
}