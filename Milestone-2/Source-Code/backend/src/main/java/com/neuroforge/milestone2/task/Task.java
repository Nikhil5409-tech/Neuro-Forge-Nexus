package com.neuroforge.milestone2.task;

import com.neuroforge.milestone2.project.Project;
import com.neuroforge.milestone2.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "tasks", schema = "milestone2")
public class Task {
    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 4000)
    private String description;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(optional = false)
    @JoinColumn(name = "assignee_id", nullable = false)
    private User assignee;

    @ManyToOne(optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status = TaskStatus.TO_DO;

    @Enumerated(EnumType.STRING)
    @Column(name = "assignment_response_status", nullable = false, length = 20)
    private AssignmentResponseStatus assignmentResponseStatus = AssignmentResponseStatus.PENDING;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @ManyToOne
    @JoinColumn(name = "archived_by_user_id")
    private User archivedBy;

    protected Task() {
    }

    public Task(
            String title,
            String description,
            Project project,
            User assignee,
            User createdBy,
            TaskPriority priority,
            LocalDate startDate,
            LocalDate dueDate
    ) {
        this.title = title;
        this.description = description;
        this.project = project;
        this.assignee = assignee;
        this.createdBy = createdBy;
        this.priority = priority;
        this.startDate = startDate;
        this.dueDate = dueDate;
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Project getProject() { return project; }
    public User getAssignee() { return assignee; }
    public User getCreatedBy() { return createdBy; }
    public TaskPriority getPriority() { return priority; }
    public TaskStatus getStatus() { return status; }
    public AssignmentResponseStatus getAssignmentResponseStatus() { return assignmentResponseStatus; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getDueDate() { return dueDate; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getArchivedAt() { return archivedAt; }

    public void updateDetails(
            String title,
            String description,
            TaskPriority priority,
            LocalDate startDate,
            LocalDate dueDate
    ) {
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.startDate = startDate;
        this.dueDate = dueDate;
    }

    public void reassign(User assignee) {
        this.assignee = assignee;
        this.assignmentResponseStatus = AssignmentResponseStatus.PENDING;
    }

    public void respondToAssignment(AssignmentResponseStatus response) {
        this.assignmentResponseStatus = response;
    }

    public void changeStatus(TaskStatus status) {
        this.status = status;
    }

    public void archive(User actor) {
        this.archivedAt = Instant.now();
        this.archivedBy = actor;
    }
}
