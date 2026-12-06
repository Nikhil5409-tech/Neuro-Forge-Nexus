package com.neuroforge.nexus.notification;

import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.task.ProjectTask;
import com.neuroforge.nexus.sprint.Sprint;
import jakarta.persistence.Column;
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
@Table(name = "notifications")
public class Notification {
    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_id")
    private ProjectTask task;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sprint_id")
    private Sprint sprint;

    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType = "GENERAL";

    @Column(nullable = false, length = 140)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Notification() { }

    public Notification(User recipient, User actor, String title, String message) {
        this(recipient, actor, "GENERAL", title, message);
    }

    public Notification(User recipient, User actor, String eventType, String title, String message) {
        this.recipient = recipient;
        this.actor = actor;
        this.title = title;
        this.message = message;
        this.read = false;
        this.eventType = eventType;
    }

    public Notification(User recipient, User actor, ProjectTask task, String eventType, String title, String message) {
        this(recipient, actor, title, message);
        this.task = task;
        this.eventType = eventType;
    }

    public Notification(User recipient, User actor, Sprint sprint, String eventType, String title, String message) {
        this(recipient, actor, title, message);
        this.sprint = sprint;
        this.eventType = eventType;
    }

    public void markRead() { this.read = true; }
    public UUID getId() { return id; }
    public User getRecipient() { return recipient; }
    public User getActor() { return actor; }
    public ProjectTask getTask() { return task; }
    public Sprint getSprint() { return sprint; }
    public String getEventType() { return eventType; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public Instant getCreatedAt() { return createdAt; }
}
