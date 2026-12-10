package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "bug_reports")
public class BugReport {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_case_id", nullable = false)
    private TestCase testCase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "execution_id", nullable = false)
    private TestExecution execution;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reported_by_id", nullable = false)
    private User reportedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_developer_id")
    private User assignedDeveloper;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, length = 4000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BugReportSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BugReportStatus status = BugReportStatus.OPEN;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected BugReport() { }

    public BugReport(Project project, TestCase testCase, TestExecution execution, User reportedBy,
                     User assignedDeveloper, String title, String description, BugReportSeverity severity) {
        this.project = project;
        this.testCase = testCase;
        this.execution = execution;
        this.reportedBy = reportedBy;
        this.assignedDeveloper = assignedDeveloper;
        this.title = title;
        this.description = description;
        this.severity = severity;
    }

    public void changeStatus(BugReportStatus status) {
        this.status = status;
        this.resolvedAt = (status == BugReportStatus.FIXED || status == BugReportStatus.VERIFIED || status == BugReportStatus.CLOSED)
                ? Instant.now() : null;
    }

    public UUID getId() { return id; }
    public Project getProject() { return project; }
    public TestCase getTestCase() { return testCase; }
    public TestExecution getExecution() { return execution; }
    public User getReportedBy() { return reportedBy; }
    public User getAssignedDeveloper() { return assignedDeveloper; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public BugReportSeverity getSeverity() { return severity; }
    public BugReportStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
}
