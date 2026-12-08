
CREATE TABLE build_records (
    id UUID PRIMARY KEY,

    workflow_name VARCHAR(255) NOT NULL,
    repository VARCHAR(255) NOT NULL,
    branch VARCHAR(255) NOT NULL,
    commit_sha VARCHAR(64) NOT NULL,

    run_id BIGINT NOT NULL,
    run_attempt INTEGER NOT NULL DEFAULT 1,
    trigger_event VARCHAR(50) NOT NULL,

    status VARCHAR(20) NOT NULL,

    run_url VARCHAR(1000),
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,

    error_summary TEXT,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_build_records_status
        CHECK (status IN ('RUNNING', 'SUCCESS', 'FAILURE', 'CANCELLED')),

    CONSTRAINT chk_build_records_run_attempt
        CHECK (run_attempt >= 1),

    CONSTRAINT uq_build_records_run
        UNIQUE (repository, run_id, run_attempt)
);

CREATE INDEX idx_build_records_created_at
    ON build_records (created_at DESC);

CREATE INDEX idx_build_records_status_created_at
    ON build_records (status, created_at DESC);

CREATE INDEX idx_build_records_workflow_created_at
    ON build_records (workflow_name, created_at DESC);
