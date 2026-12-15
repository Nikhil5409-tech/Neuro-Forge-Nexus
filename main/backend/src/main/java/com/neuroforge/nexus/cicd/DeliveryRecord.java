package com.neuroforge.nexus.cicd;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_records", indexes = {
    @Index(name = "idx_delivery_project_created", columnList = "project_id, created_at"),
    @Index(name = "idx_delivery_repository_run", columnList = "repository, run_id")
})
public class DeliveryRecord {
    public enum Kind { STAGE, DEPLOYMENT, RELEASE, ROLLBACK }
    public enum Status { PENDING, RUNNING, SUCCESS, FAILURE, SKIPPED, REQUESTED }

    @Id @GeneratedValue @UuidGenerator
    private UUID id;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20)
    private Kind kind;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20)
    private Status status;
    @Column(name="project_id", nullable=false)
    private UUID projectId;
    @Column(nullable=false, length=255)
    private String repository;
    @Column(name="run_id")
    private Long runId;
    @Column(name="stage_name", length=100)
    private String stageName;
    @Column(length=80)
    private String version;
    @Column(length=80)
    private String environment;
    @Column(name="source_commit", length=64)
    private String sourceCommit;
    @Column(name="release_notes", columnDefinition="TEXT")
    private String releaseNotes;
    @Column(name="target_record_id")
    private UUID targetRecordId;
    @Column(name="render_deploy_id", length=100)
    private String renderDeployId;
    @Column(columnDefinition="TEXT")
    private String message;
    @CreationTimestamp
    @Column(name="created_at", nullable=false, updatable=false)
    private Instant createdAt;
    @Column(name="completed_at")
    private Instant completedAt;

    protected DeliveryRecord() {}

    public DeliveryRecord(Kind kind, Status status, UUID projectId, String repository,
                          Long runId, String stageName, String version, String environment,
                          String sourceCommit, String releaseNotes, UUID targetRecordId,
                          String message, Instant completedAt) {
        this.kind=kind; this.status=status; this.projectId=projectId; this.repository=repository;
        this.runId=runId; this.stageName=stageName; this.version=version; this.environment=environment;
        this.sourceCommit=sourceCommit; this.releaseNotes=releaseNotes; this.targetRecordId=targetRecordId;
        this.message=message; this.completedAt=completedAt;
    }
    public UUID getId(){return id;} public Kind getKind(){return kind;} public Status getStatus(){return status;}
    public UUID getProjectId(){return projectId;} public String getRepository(){return repository;}
    public Long getRunId(){return runId;} public String getStageName(){return stageName;}
    public String getVersion(){return version;} public String getEnvironment(){return environment;}
    public String getSourceCommit(){return sourceCommit;} public String getReleaseNotes(){return releaseNotes;}
    public UUID getTargetRecordId(){return targetRecordId;} public String getRenderDeployId(){return renderDeployId;} public String getMessage(){return message;}
    public void setRenderDeployId(String value){this.renderDeployId=value;}
    public Instant getCreatedAt(){return createdAt;} public Instant getCompletedAt(){return completedAt;}

    public void complete(Status next, String detail, Instant at) {
        if (status != Status.RUNNING && status != Status.PENDING)
            throw new IllegalStateException("This delivery record is already complete.");
        if (next == Status.RUNNING || next == Status.PENDING || next == Status.REQUESTED)
            throw new IllegalArgumentException("A completion status is required.");
        status=next; message=detail; completedAt=at;
    }
}
