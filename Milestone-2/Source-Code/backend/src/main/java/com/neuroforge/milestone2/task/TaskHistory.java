package com.neuroforge.milestone2.task;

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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "task_history", schema = "milestone2")
public class TaskHistory {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @ManyToOne(optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private User actor;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private TaskEventType eventType;

    @Column(name = "previous_value", length = 5000)
    private String previousValue;

    @Column(name = "new_value", length = 5000)
    private String newValue;

    @Column(length = 1000)
    private String description;

    @CreationTimestamp
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected TaskHistory() {
    }

    public TaskHistory(Task task, User actor, TaskEventType eventType, String previousValue, String newValue, String description) {
        this.task = task;
        this.actor = actor;
        this.eventType = eventType;
        this.previousValue = previousValue;
        this.newValue = newValue;
        this.description = description;
    }

    public UUID getId() { return id; }
    public Task getTask() { return task; }
    public User getActor() { return actor; }
    public TaskEventType getEventType() { return eventType; }
    public String getPreviousValue() { return previousValue; }
    public String getNewValue() { return newValue; }
    public String getDescription() { return description; }
    public Instant getOccurredAt() { return occurredAt; }
}
