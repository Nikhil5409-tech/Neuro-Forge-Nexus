package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "test_executions")
public class TestExecution {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_case_id", nullable = false)
    private TestCase testCase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "executed_by_id", nullable = false)
    private User executedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TestExecutionStatus status;

    @Column(name = "actual_result", nullable = false, length = 4000)
    private String actualResult;

    @Column(length = 4000)
    private String notes;

    @CreationTimestamp
    @Column(name = "executed_at", nullable = false, updatable = false)
    private Instant executedAt;

    protected TestExecution() { }

    public TestExecution(TestCase testCase, User executedBy, TestExecutionStatus status, String actualResult, String notes) {
        this.testCase = testCase;
        this.executedBy = executedBy;
        this.status = status;
        this.actualResult = actualResult;
        this.notes = notes;
    }

    public UUID getId() { return id; }
    public TestCase getTestCase() { return testCase; }
    public User getExecutedBy() { return executedBy; }
    public TestExecutionStatus getStatus() { return status; }
    public String getActualResult() { return actualResult; }
    public String getNotes() { return notes; }
    public Instant getExecutedAt() { return executedAt; }
}
