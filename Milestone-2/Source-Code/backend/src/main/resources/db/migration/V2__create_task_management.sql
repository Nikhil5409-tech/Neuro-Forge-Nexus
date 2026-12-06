CREATE TABLE tasks (
    id UUID PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    project_id UUID NOT NULL REFERENCES projects(id),
    assignee_id UUID NOT NULL REFERENCES users(id),
    created_by_user_id UUID NOT NULL REFERENCES users(id),
    priority VARCHAR(20) NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('TO_DO', 'IN_PROGRESS', 'DONE')),
    assignment_response_status VARCHAR(20) NOT NULL CHECK (assignment_response_status IN ('PENDING', 'ACCEPTED', 'DECLINED')),
    start_date DATE NOT NULL,
    due_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMPTZ,
    archived_by_user_id UUID REFERENCES users(id),
    CONSTRAINT tasks_valid_dates CHECK (due_date >= start_date)
);

CREATE TABLE task_history (
    id UUID PRIMARY KEY,
    task_id UUID NOT NULL REFERENCES tasks(id),
    actor_user_id UUID NOT NULL REFERENCES users(id),
    event_type VARCHAR(32) NOT NULL CHECK (event_type IN (
        'CREATED', 'ASSIGNED', 'REASSIGNED', 'ASSIGNMENT_ACCEPTED', 'ASSIGNMENT_DECLINED',
        'DETAILS_UPDATED', 'PRIORITY_CHANGED', 'DATES_CHANGED', 'STATUS_CHANGED',
        'COMPLETED', 'REOPENED', 'ARCHIVED'
    )),
    previous_value VARCHAR(5000),
    new_value VARCHAR(5000),
    description VARCHAR(1000),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    recipient_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    actor_id UUID NOT NULL REFERENCES users(id),
    task_id UUID NOT NULL REFERENCES tasks(id),
    event_type VARCHAR(32) NOT NULL,
    title VARCHAR(140) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_tasks_project_created ON tasks(project_id, created_at DESC) WHERE archived_at IS NULL;
CREATE INDEX idx_tasks_assignee_created ON tasks(assignee_id, created_at DESC) WHERE archived_at IS NULL;
CREATE INDEX idx_tasks_priority_status ON tasks(priority, status) WHERE archived_at IS NULL;
CREATE INDEX idx_task_history_task_time ON task_history(task_id, occurred_at);
CREATE INDEX idx_notifications_recipient_time ON notifications(recipient_id, created_at DESC);
