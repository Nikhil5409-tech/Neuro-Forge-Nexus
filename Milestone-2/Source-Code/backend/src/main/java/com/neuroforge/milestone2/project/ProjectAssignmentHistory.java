package com.neuroforge.milestone2.project;

import com.neuroforge.milestone2.user.User;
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
@Table(name = "project_assignment_history", schema = "milestone2")
public class ProjectAssignmentHistory {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(optional = false)
    @JoinColumn(name = "previous_manager_user_id", nullable = false)
    private User previousManager;

    @ManyToOne(optional = false)
    @JoinColumn(name = "new_manager_user_id", nullable = false)
    private User newManager;

    @ManyToOne(optional = false)
    @JoinColumn(name = "assigned_by_user_id", nullable = false)
    private User assignedBy;

    @CreationTimestamp
    @jakarta.persistence.Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected ProjectAssignmentHistory() {
    }

    public ProjectAssignmentHistory(Project project, User previousManager, User newManager, User assignedBy) {
        this.project = project;
        this.previousManager = previousManager;
        this.newManager = newManager;
        this.assignedBy = assignedBy;
    }
}
