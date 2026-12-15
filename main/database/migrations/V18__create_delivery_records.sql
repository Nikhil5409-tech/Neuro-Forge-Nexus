CREATE TABLE delivery_records (
    id UUID PRIMARY KEY,
    kind VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    project_id UUID NOT NULL,
    repository VARCHAR(255) NOT NULL,
    run_id BIGINT,
    stage_name VARCHAR(100),
    version VARCHAR(80),
    environment VARCHAR(80),
    source_commit VARCHAR(64),
    release_notes TEXT,
    target_record_id UUID,
    message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,

    CONSTRAINT chk_delivery_records_kind
        CHECK (kind IN ('STAGE', 'DEPLOYMENT', 'RELEASE', 'ROLLBACK')),
    CONSTRAINT chk_delivery_records_status
        CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILURE', 'SKIPPED', 'REQUESTED'))
);

CREATE INDEX idx_delivery_project_created
    ON delivery_records (project_id, created_at DESC);

CREATE INDEX idx_delivery_repository_run
    ON delivery_records (repository, run_id);

CREATE INDEX idx_delivery_kind_status
    ON delivery_records (kind, status, created_at DESC);

CREATE UNIQUE INDEX uq_delivery_stage_run
    ON delivery_records (repository, run_id, stage_name)
    WHERE kind = 'STAGE' AND run_id IS NOT NULL AND stage_name IS NOT NULL;
