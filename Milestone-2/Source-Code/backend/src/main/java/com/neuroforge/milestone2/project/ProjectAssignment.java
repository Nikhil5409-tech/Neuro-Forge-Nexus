package com.neuroforge.milestone2.project;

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
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "project_assignments", schema = "milestone2")
public class ProjectAssignment {
    public enum ResponseStatus { ASSIGNED, ACCEPTED, DECLINED }

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(optional = false)
    @JoinColumn(name = "manager_user_id", nullable = false)
    private User manager;

    @ManyToOne(optional = false)
    @JoinColumn(name = "assigned_by_user_id", nullable = false)
    private User assignedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "response_status", nullable = false, length = 20)
    private ResponseStatus responseStatus = ResponseStatus.ASSIGNED;

    @Column(name = "assigned_at", nullable = false)
    private Instant assignedAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    protected ProjectAssignment() {
    }

    public ProjectAssignment(Project project, User manager, User assignedBy) {
        this.project = project;
        this.manager = manager;
        this.assignedBy = assignedBy;
        this.assignedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Project getProject() { return project; }
    public User getManager() { return manager; }
    public ResponseStatus getResponseStatus() { return responseStatus; }
    public Instant getAssignedAt() { return assignedAt; }

    public void reassign(User manager, User assignedBy) {
        this.manager = manager;
        this.assignedBy = assignedBy;
        this.responseStatus = ResponseStatus.ASSIGNED;
        this.respondedAt = null;
        this.assignedAt = Instant.now();
    }

    public void respond(ResponseStatus responseStatus) {
        this.responseStatus = responseStatus;
        this.respondedAt = Instant.now();
    }
}
