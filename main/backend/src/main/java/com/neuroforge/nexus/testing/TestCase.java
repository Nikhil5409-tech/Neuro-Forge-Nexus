package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.task.ProjectTask;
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
import java.util.UUID;

@Entity
@Table(name = "test_cases")
public class TestCase {
    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_id")
    private ProjectTask task;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_developer_id")
    private User assignedDeveloper;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, length = 4000)
    private String description;

    @Column(length = 4000)
    private String preconditions;

    @Column(name = "test_steps", nullable = false, columnDefinition = "text")
    private String testSteps;

    @Column(name = "expected_result", nullable = false, length = 4000)
    private String expectedResult;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TestCasePriority priority;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private User createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    protected TestCase() { }

    public TestCase(Project project, ProjectTask task, User assignedDeveloper, String title, String description, String preconditions,
                    String testSteps, String expectedResult, TestCasePriority priority, User createdBy) {
        this.project = project;
        this.task = task;
        this.assignedDeveloper = assignedDeveloper;
        this.title = title;
        this.description = description;
        this.preconditions = preconditions;
        this.testSteps = testSteps;
        this.expectedResult = expectedResult;
        this.priority = priority;
        this.createdBy = createdBy;
    }

    public void update(String title, String description, String preconditions,
                       String testSteps, String expectedResult, TestCasePriority priority) {
        this.title = title;
        this.description = description;
        this.preconditions = preconditions;
        this.testSteps = testSteps;
        this.expectedResult = expectedResult;
        this.priority = priority;
    }

    public void assignTask(ProjectTask task, User assignedDeveloper) {
        this.task = task;
        this.assignedDeveloper = assignedDeveloper;
    }

    public void archive() { this.archivedAt = Instant.now(); }

    public UUID getId() { return id; }
    public Project getProject() { return project; }
    public ProjectTask getTask() { return task; }
    public User getAssignedDeveloper() { return assignedDeveloper; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getPreconditions() { return preconditions; }
    public String getTestSteps() { return testSteps; }
    public String getExpectedResult() { return expectedResult; }
    public TestCasePriority getPriority() { return priority; }
    public User getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getArchivedAt() { return archivedAt; }
}
