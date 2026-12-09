CREATE TABLE project_devops_assignments (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id),
    assigned_by_id UUID NOT NULL REFERENCES users(id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_project_devops_assignment UNIQUE (project_id, user_id)
);

CREATE INDEX idx_project_devops_assignments_user
    ON project_devops_assignments (user_id);

CREATE INDEX idx_project_devops_assignments_project
    ON project_devops_assignments (project_id);
