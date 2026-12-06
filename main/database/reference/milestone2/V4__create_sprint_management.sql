CREATE TABLE sprints (
    id UUID PRIMARY KEY,
    name VARCHAR(140) NOT NULL,
    goal VARCHAR(1000),
    description VARCHAR(4000),
    project_id UUID NOT NULL REFERENCES projects(id),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    archived_at TIMESTAMPTZ,
    archived_by_user_id UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sprints_status CHECK (status IN ('PLANNED', 'ACTIVE', 'COMPLETED')),
    CONSTRAINT chk_sprints_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_sprints_project_status_dates
    ON sprints(project_id, status, start_date)
    WHERE archived_at IS NULL;

CREATE TABLE sprint_tasks (
    id UUID PRIMARY KEY,
    sprint_id UUID NOT NULL REFERENCES sprints(id),
    task_id UUID NOT NULL REFERENCES tasks(id),
    CONSTRAINT uq_sprint_tasks_task UNIQUE (task_id)
);

ALTER TABLE notifications
    ALTER COLUMN task_id DROP NOT NULL,
    ADD COLUMN sprint_id UUID REFERENCES sprints(id),
    ADD CONSTRAINT chk_notifications_exactly_one_parent CHECK (
        (task_id IS NOT NULL AND sprint_id IS NULL)
        OR (task_id IS NULL AND sprint_id IS NOT NULL)
    );

CREATE INDEX idx_notifications_sprint_created
    ON notifications(sprint_id, created_at DESC)
    WHERE sprint_id IS NOT NULL;
