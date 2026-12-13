package com.neuroforge.nexus.project;

import com.neuroforge.nexus.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "projects")
public class Project {
    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, length = 140)
    private String name;

    @Column(nullable = false, length = 4000)
    private String description;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate deadline;

    @Column(name = "repository_url", length = 1000)
    private String repositoryUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "ci_provisioning_status", nullable = false, length = 24)
    private CiProvisioningStatus ciProvisioningStatus =
            CiProvisioningStatus.NOT_CONFIGURED;

    @Column(name = "ci_provisioning_error", columnDefinition = "TEXT")
    private String ciProvisioningError;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ProjectStatus status;

    @Column(nullable = false)
    private boolean acknowledged;

    @Enumerated(EnumType.STRING)
    @Column(name = "assignment_status", nullable = false, length = 20)
    private ProjectAssignmentStatus assignmentStatus = ProjectAssignmentStatus.ASSIGNED;

    @Enumerated(EnumType.STRING)
    @Column(name = "workspace_status", nullable = false, length = 20)
    private WorkspaceProjectStatus workspaceStatus = WorkspaceProjectStatus.PLANNED;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manager_id", nullable = false)
    private User manager;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "archived_by_user_id")
    private User archivedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Project() { }

    public Project(String name, String description, LocalDate startDate, LocalDate deadline, String repositoryUrl, User manager, User createdBy) {
        this.name = name;
        this.description = description;
        this.startDate = startDate;
        this.deadline = deadline;
        this.repositoryUrl = repositoryUrl;
        this.manager = manager;
        this.createdBy = createdBy;
        this.status = ProjectStatus.ASSIGNED;
        this.acknowledged = false;
        this.ciProvisioningStatus = repositoryUrl == null || repositoryUrl.isBlank()
                ? CiProvisioningStatus.NOT_CONFIGURED
                : CiProvisioningStatus.PENDING;
    }

    public void markCiProvisioningPending() {
        this.ciProvisioningStatus = CiProvisioningStatus.PENDING;
        this.ciProvisioningError = null;
    }

    public void markCiProvisioningConfigured() {
        this.ciProvisioningStatus = CiProvisioningStatus.CONFIGURED;
        this.ciProvisioningError = null;
    }

    public void markCiProvisioningFailed(String message) {
        this.ciProvisioningStatus = CiProvisioningStatus.FAILED;
        this.ciProvisioningError = message;
    }

    public void acknowledge() {
        this.acknowledged = true;
        this.status = ProjectStatus.ACKNOWLEDGED;
        this.assignmentStatus = ProjectAssignmentStatus.ACCEPTED;
    }

    public void markInProgress() { this.status = ProjectStatus.IN_PROGRESS; }
    public void respondToAssignment(ProjectAssignmentStatus status) {
        this.assignmentStatus = status;
        this.acknowledged = status == ProjectAssignmentStatus.ACCEPTED;
        if (status == ProjectAssignmentStatus.ACCEPTED && this.status == ProjectStatus.ASSIGNED) {
            this.status = ProjectStatus.ACKNOWLEDGED;
        }
    }
    public void reassignManager(User manager) {
        this.manager = manager;
        this.assignmentStatus = ProjectAssignmentStatus.ASSIGNED;
        this.acknowledged = false;
        if (this.status == ProjectStatus.ACKNOWLEDGED) this.status = ProjectStatus.ASSIGNED;
    }
    public void updateRepositoryUrl(String repositoryUrl) { this.repositoryUrl = repositoryUrl; }
    public void updateDetails(String name, String description, LocalDate startDate, LocalDate deadline) {
        this.name = name;
        this.description = description;
        this.startDate = startDate;
        this.deadline = deadline;
    }
    public void changeWorkspaceStatus(WorkspaceProjectStatus status) {
        this.workspaceStatus = status;
    }
    public void archive(User actor) {
        this.archivedAt = Instant.now();
        this.archivedBy = actor;
    }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getDeadline() { return deadline; }
    public String getRepositoryUrl() { return repositoryUrl; }
    public CiProvisioningStatus getCiProvisioningStatus() { return ciProvisioningStatus; }
    public String getCiProvisioningError() { return ciProvisioningError; }
    public ProjectStatus getStatus() { return status; }
    public boolean isAcknowledged() { return acknowledged; }
    public ProjectAssignmentStatus getAssignmentStatus() { return assignmentStatus; }
    public WorkspaceProjectStatus getWorkspaceStatus() { return workspaceStatus; }
    public Instant getArchivedAt() { return archivedAt; }
    public User getArchivedBy() { return archivedBy; }
    public User getManager() { return manager; }
    public User getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}