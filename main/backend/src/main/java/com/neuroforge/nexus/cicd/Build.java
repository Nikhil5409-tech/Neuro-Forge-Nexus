
package com.neuroforge.nexus.cicd;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;
import java.util.Objects;

@Entity
@Table(name = "build_records")
public class Build {

    public enum Status {
        RUNNING,
        SUCCESS,
        FAILURE,
        CANCELLED
    }

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @Column(name = "workflow_name", nullable = false, length = 255)
    private String workflowName;

    @Column(nullable = false, length = 255)
    private String repository;

    @Column(nullable = false, length = 255)
    private String branch;

    @Column(name = "commit_sha", nullable = false, length = 64)
    private String commitSha;

    @Column(name = "run_id", nullable = false)
    private Long runId;

    @Column(name = "run_attempt", nullable = false)
    private Integer runAttempt = 1;

    @Column(name = "trigger_event", nullable = false, length = 50)
    private String triggerEvent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "run_url", length = 1000)
    private String runUrl;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "error_summary", columnDefinition = "TEXT")
    private String errorSummary;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Build() {
    }

    public Build(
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
        this.workflowName = Objects.requireNonNull(workflowName);
        this.repository = Objects.requireNonNull(repository);
        this.branch = Objects.requireNonNull(branch);
        this.commitSha = Objects.requireNonNull(commitSha);
        this.runId = Objects.requireNonNull(runId);
        this.runAttempt = runAttempt == null ? 1 : runAttempt;
        this.triggerEvent = Objects.requireNonNull(triggerEvent);
        this.runUrl = runUrl;
        this.startedAt = Objects.requireNonNull(startedAt);
        this.status = Status.RUNNING;

        if (this.runAttempt < 1) {
            throw new IllegalArgumentException("Run attempt must be at least 1");
        }
    }

    public void complete(
            Status newStatus,
            Instant completedAt,
            String errorSummary
    ) {
        Objects.requireNonNull(newStatus, "Build status is required");
        Objects.requireNonNull(completedAt, "Completion time is required");

        if (newStatus == Status.RUNNING) {
            throw new IllegalArgumentException(
                    "A completed build cannot have RUNNING status"
            );
        }

        if (completedAt.isBefore(startedAt)) {
            throw new IllegalArgumentException(
                    "Completion time cannot be before start time"
            );
        }

        if (status != Status.RUNNING) {
            boolean sameCompletion =
                    status == newStatus
                    && completedAt.equals(this.completedAt)
                    && Objects.equals(errorSummary, this.errorSummary);

            if (sameCompletion) {
                return;
            }

            throw new IllegalStateException(
                    "Build has already been completed"
            );
        }

        this.status = newStatus;
        this.completedAt = completedAt;
        this.errorSummary = errorSummary;
    }

    public UUID getId() {
        return id;
    }

    public String getWorkflowName() {
        return workflowName;
    }

    public String getRepository() {
        return repository;
    }

    public String getBranch() {
        return branch;
    }

    public String getCommitSha() {
        return commitSha;
    }

    public Long getRunId() {
        return runId;
    }

    public Integer getRunAttempt() {
        return runAttempt;
    }

    public String getTriggerEvent() {
        return triggerEvent;
    }

    public Status getStatus() {
        return status;
    }

    public String getRunUrl() {
        return runUrl;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public String getErrorSummary() {
        return errorSummary;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
