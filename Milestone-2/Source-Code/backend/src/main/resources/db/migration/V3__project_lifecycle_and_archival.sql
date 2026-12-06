ALTER TABLE projects
    ADD COLUMN archived_at TIMESTAMPTZ,
    ADD COLUMN archived_by_user_id UUID REFERENCES users(id);

CREATE INDEX idx_projects_active_created
    ON projects(created_at DESC)
    WHERE archived_at IS NULL;

CREATE TABLE project_assignment_history (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id),
    previous_manager_user_id UUID NOT NULL REFERENCES users(id),
    new_manager_user_id UUID NOT NULL REFERENCES users(id),
    assigned_by_user_id UUID NOT NULL REFERENCES users(id),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_project_assignment_history_project_time
    ON project_assignment_history(project_id, occurred_at DESC);
