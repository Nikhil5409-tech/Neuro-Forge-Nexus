package com.neuroforge.nexus.sprint;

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
@Table(name = "sprints")
public class Sprint {
    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, length = 140)
    private String name;

    @Column(length = 1000)
    private String goal;

    @Column(length = 4000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SprintStatus status = SprintStatus.PLANNED;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "archived_by_user_id")
    private User archivedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Sprint() { }

    public Sprint(String name, String goal, String description, Project project, LocalDate startDate, LocalDate endDate) {
        this.name = name;
        this.goal = goal;
        this.description = description;
        this.project = project;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public void update(String name, String goal, String description, LocalDate startDate, LocalDate endDate) {
        this.name = name;
        this.goal = goal;
        this.description = description;
        this.startDate = startDate;
        this.endDate = endDate;
    }
    public void changeStatus(SprintStatus status) { this.status = status; }
    public void archive(User actor) {
        this.archivedAt = Instant.now();
        this.archivedBy = actor;
    }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getGoal() { return goal; }
    public String getDescription() { return description; }
    public Project getProject() { return project; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public SprintStatus getStatus() { return status; }
    public Instant getArchivedAt() { return archivedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
