CREATE TABLE test_cases (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    title VARCHAR(180) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    preconditions VARCHAR(4000),
    test_steps TEXT NOT NULL,
    expected_result VARCHAR(4000) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    created_by_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMPTZ
);

CREATE INDEX idx_test_cases_project_created ON test_cases (project_id, created_at DESC)
    WHERE archived_at IS NULL;
