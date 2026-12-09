ALTER TABLE test_cases
    ADD COLUMN task_id UUID REFERENCES project_tasks(id),
    ADD COLUMN assigned_developer_id UUID REFERENCES users(id);

CREATE INDEX idx_test_cases_task ON test_cases (task_id)
    WHERE task_id IS NOT NULL;

CREATE INDEX idx_test_cases_assigned_developer ON test_cases (assigned_developer_id)
    WHERE assigned_developer_id IS NOT NULL;
