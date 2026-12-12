DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'test_executions'
          AND column_name = 'result'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'test_executions'
          AND column_name = 'status'
    ) THEN
        ALTER TABLE test_executions RENAME COLUMN result TO status;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'test_executions'
          AND column_name = 'execution_notes'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'test_executions'
          AND column_name = 'actual_result'
    ) THEN
        ALTER TABLE test_executions
            RENAME COLUMN execution_notes TO actual_result;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'test_executions'
          AND column_name = 'notes'
    ) THEN
        ALTER TABLE test_executions ADD COLUMN notes VARCHAR(4000);
    END IF;
END $$;

ALTER TABLE test_executions
    ALTER COLUMN actual_result TYPE VARCHAR(4000)
    USING actual_result::VARCHAR(4000);

ALTER TABLE test_executions
    ALTER COLUMN actual_result SET NOT NULL;

CREATE TABLE IF NOT EXISTS bug_reports (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    test_case_id UUID NOT NULL REFERENCES test_cases(id),
    execution_id UUID NOT NULL REFERENCES test_executions(id),
    reported_by_id UUID NOT NULL REFERENCES users(id),
    assigned_developer_id UUID REFERENCES users(id),
    title VARCHAR(180) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_bug_reports_project_status
    ON bug_reports (project_id, status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_bug_reports_assignee_status
    ON bug_reports (assigned_developer_id, status);