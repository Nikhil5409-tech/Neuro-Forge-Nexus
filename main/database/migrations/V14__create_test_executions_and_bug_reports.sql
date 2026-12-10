CREATE TABLE test_executions (
    id UUID PRIMARY KEY,
    test_case_id UUID NOT NULL REFERENCES test_cases(id) ON DELETE CASCADE,
    executed_by_id UUID NOT NULL REFERENCES users(id),
    status VARCHAR(20) NOT NULL,
    actual_result VARCHAR(4000) NOT NULL,
    notes VARCHAR(4000),
    executed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_test_executions_case_date ON test_executions (test_case_id, executed_at DESC);

CREATE TABLE bug_reports (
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

CREATE INDEX idx_bug_reports_project_status ON bug_reports (project_id, status, created_at DESC);
CREATE INDEX idx_bug_reports_assignee_status ON bug_reports (assigned_developer_id, status);
