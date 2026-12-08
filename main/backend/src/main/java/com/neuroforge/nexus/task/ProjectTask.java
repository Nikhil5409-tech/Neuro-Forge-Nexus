package com.neuroforge.nexus.task;

import com.neuroforge.nexus.project.Project;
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
@Table(name = "project_tasks")
public class ProjectTask {
    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 4000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status;

    @Column(nullable = false)
    private LocalDate deadline;

    @Column(name = "story_points", nullable = false)
    private Integer storyPoints = 1;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "workflow_status", nullable = false, length = 20)
    private TaskWorkflowStatus workflowStatus = TaskWorkflowStatus.TO_DO;

    @Enumerated(EnumType.STRING)
    @Column(name = "assignment_response_status", nullable = false, length = 20)
    private AssignmentResponseStatus assignmentResponseStatus = AssignmentResponseStatus.PENDING;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignee_id", nullable = false)
    private User assignee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "archived_by_user_id")
    private User archivedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProjectTask() { }

    public ProjectTask(String title, String description, Priority priority, LocalDate deadline, Project project, User assignee, User createdBy) {
        this(title, description, priority, project.getStartDate(), deadline, project, assignee, createdBy);
    }

    public ProjectTask(String title, String description, Priority priority, LocalDate startDate, LocalDate deadline,
                       Project project, User assignee, User createdBy) {
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.startDate = startDate;
        this.deadline = deadline;
        this.project = project;
        this.assignee = assignee;
        this.createdBy = createdBy;
        this.status = TaskStatus.ASSIGNED;
    }

    public void respond(TaskStatus status) {
        this.status = status;
        this.assignmentResponseStatus = status == TaskStatus.ACCEPTED
                ? AssignmentResponseStatus.ACCEPTED : AssignmentResponseStatus.DECLINED;
        this.workflowStatus = TaskWorkflowStatus.TO_DO;
        this.updatedAt = Instant.now();
    }
    public void respondToAssignment(AssignmentResponseStatus status) {
        this.assignmentResponseStatus = status;
        this.status = status == AssignmentResponseStatus.ACCEPTED ? TaskStatus.ACCEPTED : TaskStatus.REJECTED;
        this.workflowStatus = TaskWorkflowStatus.TO_DO;
        this.updatedAt = Instant.now();
    }
    public void updateDetails(String title, String description, Priority priority, LocalDate startDate, LocalDate deadline, Integer storyPoints) {
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.startDate = startDate;
        this.deadline = deadline;
        this.storyPoints = storyPoints;
        this.updatedAt = Instant.now();
    }
    public void setStoryPoints(Integer storyPoints) {
        this.storyPoints = storyPoints;
        this.updatedAt = Instant.now();
    }
    public void reassign(User assignee) {
        this.assignee = assignee;
        this.assignmentResponseStatus = AssignmentResponseStatus.PENDING;
        this.status = TaskStatus.ASSIGNED;
        this.workflowStatus = TaskWorkflowStatus.TO_DO;
        this.updatedAt = Instant.now();
    }
    public void changeWorkflowStatus(TaskWorkflowStatus status) {
        this.workflowStatus = status;
        this.status = switch (status) {
            case TO_DO -> assignmentResponseStatus == AssignmentResponseStatus.ACCEPTED
                    ? TaskStatus.ACCEPTED : TaskStatus.ASSIGNED;
            case IN_PROGRESS -> TaskStatus.IN_PROGRESS;
            case DONE -> TaskStatus.COMPLETED;
        };
        this.updatedAt = Instant.now();
    }
    public void archive(User actor) {
        this.archivedAt = Instant.now();
        this.archivedBy = actor;
        this.updatedAt = this.archivedAt;
    }
    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Priority getPriority() { return priority; }
    public Integer getStoryPoints() { return storyPoints; }
    public TaskStatus getStatus() { return status; }
    public LocalDate getDeadline() { return deadline; }
    public LocalDate getStartDate() { return startDate; }
    public TaskWorkflowStatus getWorkflowStatus() { return workflowStatus; }
    public AssignmentResponseStatus getAssignmentResponseStatus() { return assignmentResponseStatus; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getArchivedAt() { return archivedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Project getProject() { return project; }
    public User getAssignee() { return assignee; }
    public User getCreatedBy() { return createdBy; }
}
