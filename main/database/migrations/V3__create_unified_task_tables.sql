CREATE TABLE project_tasks (
    id UUID PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    priority VARCHAR(20) NOT NULL
        CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL', 'URGENT')),
    status VARCHAR(20) NOT NULL
        CHECK (status IN ('ASSIGNED', 'ACCEPTED', 'REJECTED', 'IN_PROGRESS', 'COMPLETED')),
    deadline DATE NOT NULL,
    start_date DATE NOT NULL,
    workflow_status VARCHAR(20) NOT NULL DEFAULT 'TO_DO'
        CHECK (workflow_status IN ('TO_DO', 'IN_PROGRESS', 'DONE')),
    assignment_response_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (assignment_response_status IN ('PENDING', 'ACCEPTED', 'DECLINED')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMPTZ,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE RESTRICT,
    assignee_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_by_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    archived_by_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT project_tasks_valid_dates CHECK (deadline >= start_date),
    CONSTRAINT uq_project_tasks_id_project UNIQUE (id, project_id)
);

CREATE TABLE task_history (
    id UUID PRIMARY KEY,
    task_id UUID NOT NULL REFERENCES project_tasks(id) ON DELETE RESTRICT,
    actor_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    event_type VARCHAR(40) NOT NULL,
    previous_value TEXT,
    new_value TEXT,
    details VARCHAR(1000) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
