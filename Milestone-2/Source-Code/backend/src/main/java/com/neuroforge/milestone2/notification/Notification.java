package com.neuroforge.milestone2.notification;

import com.neuroforge.milestone2.task.Task;
import com.neuroforge.milestone2.sprint.Sprint;
import com.neuroforge.milestone2.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications", schema = "milestone2")
public class Notification {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @ManyToOne(optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private User actor;

    @ManyToOne
    @JoinColumn(name = "task_id")
    private Task task;

    @ManyToOne
    @JoinColumn(name = "sprint_id")
    private Sprint sprint;

    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;

    @Column(nullable = false, length = 140)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Notification() {
    }

    public Notification(User recipient, User actor, Task task, String eventType, String title, String message) {
        this.recipient = recipient;
        this.actor = actor;
        this.task = task;
        this.sprint = null;
        this.eventType = eventType;
        this.title = title;
        this.message = message;
    }

    public Notification(
            User recipient,
            User actor,
            Sprint sprint,
            String eventType,
            String title,
            String message
    ) {
        this.recipient = recipient;
        this.actor = actor;
        this.task = null;
        this.sprint = sprint;
        this.eventType = eventType;
        this.title = title;
        this.message = message;
    }

    public UUID getId() { return id; }
    public User getRecipient() { return recipient; }
    public User getActor() { return actor; }
    public Task getTask() { return task; }
    public Sprint getSprint() { return sprint; }
    public String getEventType() { return eventType; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public Instant getCreatedAt() { return createdAt; }

    public void markRead() {
        this.read = true;
    }
}
