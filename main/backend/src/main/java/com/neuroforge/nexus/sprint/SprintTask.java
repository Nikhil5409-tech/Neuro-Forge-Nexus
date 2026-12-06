package com.neuroforge.nexus.sprint;

import com.neuroforge.nexus.task.ProjectTask;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sprint_tasks")
public class SprintTask {
    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sprint_id", nullable = false)
    private Sprint sprint;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private ProjectTask task;

    @CreationTimestamp
    @jakarta.persistence.Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;

    protected SprintTask() { }
    public SprintTask(Sprint sprint, ProjectTask task) {
        this.sprint = sprint;
        this.task = task;
    }
    public UUID getId() { return id; }
    public Sprint getSprint() { return sprint; }
    public ProjectTask getTask() { return task; }
    public Instant getAddedAt() { return addedAt; }
}
