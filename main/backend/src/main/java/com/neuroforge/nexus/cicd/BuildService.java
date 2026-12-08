
package com.neuroforge.nexus.cicd;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class BuildService {

    private final BuildRepository buildRepository;

    public BuildService(BuildRepository buildRepository) {
        this.buildRepository = buildRepository;
    }

    @Transactional
    public Build startBuild(
            String workflowName,
            String repository,
            String branch,
            String commitSha,
            Long runId,
            Integer runAttempt,
            String triggerEvent,
            String runUrl,
            Instant startedAt
    ) {
        requireText(workflowName, "Workflow name", 255);
        requireText(repository, "Repository", 255);
        requireText(branch, "Branch", 255);
        requireText(commitSha, "Commit SHA", 64);
        requireText(triggerEvent, "Trigger event", 50);

        Objects.requireNonNull(runId, "Run ID is required");
        Objects.requireNonNull(startedAt, "Start time is required");

        if (runId <= 0) {
            throw new IllegalArgumentException("Run ID must be positive");
        }

        int attempt = runAttempt == null ? 1 : runAttempt;

        if (attempt < 1) {
            throw new IllegalArgumentException(
                    "Run attempt must be at least 1"
            );
        }

        if (runUrl != null && runUrl.length() > 1000) {
            throw new IllegalArgumentException("Run URL is too long");
        }

        return buildRepository
                .findByRepositoryAndRunIdAndRunAttempt(
                        repository, runId, attempt
                )
                .orElseGet(() -> buildRepository.save(
                        new Build(
                                workflowName,
                                repository,
                                branch,
                                commitSha,
                                runId,
                                attempt,
                                triggerEvent,
                                runUrl,
                                startedAt
                        )
                ));
    }

    @Transactional
    public Build completeBuild(
            String repository,
            Long runId,
            Integer runAttempt,
            Build.Status status,
            Instant completedAt,
            String errorSummary
    ) {
        requireText(repository, "Repository", 255);
        Objects.requireNonNull(runId, "Run ID is required");
        Objects.requireNonNull(status, "Build status is required");
        Objects.requireNonNull(completedAt, "Completion time is required");

        if (runId <= 0) {
            throw new IllegalArgumentException("Run ID must be positive");
        }

        int attempt = runAttempt == null ? 1 : runAttempt;

        if (attempt < 1) {
            throw new IllegalArgumentException(
                    "Run attempt must be at least 1"
            );
        }

        Build build = buildRepository
                .findByRepositoryAndRunIdAndRunAttempt(
                        repository, runId, attempt
                )
                .orElseThrow(() -> new EntityNotFoundException(
                        "Build record not found"
                ));

        build.complete(status, completedAt, errorSummary);

        return buildRepository.save(build);
    }

    @Transactional(readOnly = true)
    public List<Build> getAllBuilds() {
        return buildRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<Build> getBuildsByStatus(Build.Status status) {
        Objects.requireNonNull(status, "Build status is required");

        return buildRepository.findByStatusOrderByCreatedAtDesc(status);
    }

    private void requireText(
            String value,
            String fieldName,
            int maxLength
    ) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " is required"
            );
        }

        if (value.length() > maxLength) {
            throw new IllegalArgumentException(
                    fieldName + " exceeds " + maxLength + " characters"
            );
        }
    }
}
