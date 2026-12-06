ALTER TABLE projects
    ADD COLUMN workspace_status VARCHAR(20) NOT NULL DEFAULT 'PLANNED'
        CHECK (workspace_status IN ('PLANNED', 'ACTIVE', 'COMPLETED')),
    ADD COLUMN archived_at TIMESTAMPTZ,
    ADD COLUMN archived_by_user_id UUID REFERENCES users(id);

UPDATE projects
SET workspace_status = CASE status
    WHEN 'IN_PROGRESS' THEN 'ACTIVE'
    WHEN 'COMPLETED' THEN 'COMPLETED'
    ELSE 'PLANNED'
END;

CREATE INDEX idx_projects_active_workspace_status
    ON projects(workspace_status, created_at DESC)
    WHERE archived_at IS NULL;
