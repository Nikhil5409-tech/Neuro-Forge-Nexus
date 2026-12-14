package com.neuroforge.nexus.cicd;

import com.neuroforge.nexus.project.ProjectDevOpsAssignment;
import com.neuroforge.nexus.project.ProjectDevOpsAssignmentRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.user.Role;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class BuildService {

    private final BuildRepository buildRepository;
    private final ProjectDevOpsAssignmentRepository devopsAssignments;
    private final CurrentUser currentUser;

    public BuildService(
            BuildRepository buildRepository,
            ProjectDevOpsAssignmentRepository devopsAssignments,
            CurrentUser currentUser
    ) {
        this.buildRepository = buildRepository;
        this.devopsAssignments = devopsAssignments;
        this.currentUser = currentUser;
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
            throw new IllegalArgumentException("Run attempt must be at least 1");
        }
        if (runUrl != null && runUrl.length() > 1000) {
            throw new IllegalArgumentException("Run URL is too long");
        }

        return buildRepository.findByRepositoryAndRunIdAndRunAttempt(repository, runId, attempt)
                .orElseGet(() -> buildRepository.save(new Build(
                        workflowName, repository, branch, commitSha, runId, attempt,
                        triggerEvent, runUrl, startedAt
                )));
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
            throw new IllegalArgumentException("Run attempt must be at least 1");
        }

        Build build = buildRepository.findByRepositoryAndRunIdAndRunAttempt(repository, runId, attempt)
                .orElseThrow(() -> new EntityNotFoundException("Build record not found"));
        build.complete(status, completedAt, errorSummary);
        return buildRepository.save(build);
    }

    @Transactional(readOnly = true)
    public List<Build> getAllBuilds() {
        List<Build> builds = buildRepository.findAllByOrderByCreatedAtDesc();
        return visibleBuilds(builds);
    }

    @Transactional(readOnly = true)
    public List<Build> getBuildsByStatus(Build.Status status) {
        Objects.requireNonNull(status, "Build status is required");
        return visibleBuilds(buildRepository.findByStatusOrderByCreatedAtDesc(status));
    }

    private List<Build> visibleBuilds(List<Build> builds) {
        var actor = currentUser.require();
        if (actor.getRole() == Role.ADMIN) {
            return builds;
        }
        if (actor.getRole() != Role.DEVOPS_ENGINEER) {
            return List.of();
        }

        Set<String> assignedRepositories = devopsAssignments
                .findByUserIdOrderByAssignedAtDesc(actor.getId())
                .stream()
                .map(ProjectDevOpsAssignment::getProject)
                .filter(project -> project.getArchivedAt() == null)
                .map(project -> project.getRepositoryUrl())
                .filter(url -> url != null && !url.isBlank())
                .map(BuildService::normalizeRepository)
                .collect(Collectors.toSet());

        return builds.stream()
                .filter(build -> assignedRepositories.contains(normalizeRepository(build.getRepository())))
                .toList();
    }

    private static String normalizeRepository(String value) {
        return value.trim()
                .replaceFirst("(?i)^git@github\\.com:", "")
                .replaceFirst("(?i)^https?://(www\\.)?github\\.com/", "")
                .replaceFirst("(?i)\\.git$", "")
                .replaceFirst("/$", "")
                .toLowerCase(Locale.ROOT);
    }

    private void requireText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        if (value.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " exceeds " + maxLength + " characters");
        }
    }
}
