ALTER TABLE projects
    ADD COLUMN assignment_status VARCHAR(20) NOT NULL DEFAULT 'ASSIGNED'
        CHECK (assignment_status IN ('ASSIGNED', 'ACCEPTED', 'DECLINED'));

ALTER TABLE projects
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;

UPDATE projects
SET assignment_status = CASE WHEN acknowledged THEN 'ACCEPTED' ELSE 'ASSIGNED' END;

ALTER TABLE project_tasks DROP CONSTRAINT project_tasks_priority_check;
ALTER TABLE project_tasks
    ADD CONSTRAINT project_tasks_priority_check
        CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL', 'URGENT'));

ALTER TABLE project_tasks
    ADD COLUMN start_date DATE,
    ADD COLUMN workflow_status VARCHAR(20) NOT NULL DEFAULT 'TO_DO'
        CHECK (workflow_status IN ('TO_DO', 'IN_PROGRESS', 'DONE')),
    ADD COLUMN assignment_response_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (assignment_response_status IN ('PENDING', 'ACCEPTED', 'DECLINED')),
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN archived_at TIMESTAMPTZ,
    ADD COLUMN archived_by_user_id UUID REFERENCES users(id);

UPDATE project_tasks task
SET start_date = project.start_date,
    workflow_status = CASE task.status
        WHEN 'IN_PROGRESS' THEN 'IN_PROGRESS'
        WHEN 'COMPLETED' THEN 'DONE'
        ELSE 'TO_DO'
    END,
    assignment_response_status = CASE task.status
        WHEN 'ACCEPTED' THEN 'ACCEPTED'
        WHEN 'REJECTED' THEN 'DECLINED'
        WHEN 'IN_PROGRESS' THEN 'ACCEPTED'
        WHEN 'COMPLETED' THEN 'ACCEPTED'
        ELSE 'PENDING'
    END
FROM projects project
WHERE project.id = task.project_id;

ALTER TABLE project_tasks ALTER COLUMN start_date SET NOT NULL;
CREATE INDEX idx_tasks_archived_project ON project_tasks(project_id, archived_at);
CREATE INDEX idx_tasks_sprint_workflow ON project_tasks(workflow_status);

CREATE TABLE project_members (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id),
    added_by_id UUID NOT NULL REFERENCES users(id),
    added_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_project_members_project_user UNIQUE (project_id, user_id)
);

INSERT INTO project_members (id, project_id, user_id, added_by_id)
SELECT gen_random_uuid(), project_id, assignee_id, created_by_id
FROM project_tasks
GROUP BY project_id, assignee_id, created_by_id
ON CONFLICT (project_id, user_id) DO NOTHING;

CREATE INDEX idx_project_members_user ON project_members(user_id, project_id);

CREATE TABLE project_assignment_history (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    previous_manager_id UUID REFERENCES users(id),
    new_manager_id UUID NOT NULL REFERENCES users(id),
    changed_by_id UUID NOT NULL REFERENCES users(id),
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO project_assignment_history (id, project_id, previous_manager_id, new_manager_id, changed_by_id, changed_at)
SELECT gen_random_uuid(), id, NULL, manager_id, created_by_id, created_at
FROM projects;

CREATE INDEX idx_project_assignment_history_project
    ON project_assignment_history(project_id, changed_at DESC);

CREATE TABLE task_history (
    id UUID PRIMARY KEY,
    task_id UUID NOT NULL REFERENCES project_tasks(id) ON DELETE CASCADE,
    actor_id UUID REFERENCES users(id) ON DELETE SET NULL,
    event_type VARCHAR(40) NOT NULL,
    previous_value TEXT,
    new_value TEXT,
    details VARCHAR(1000) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_task_history_task ON task_history(task_id, occurred_at);

CREATE TABLE sprints (
    id UUID PRIMARY KEY,
    name VARCHAR(140) NOT NULL,
    goal VARCHAR(1000),
    description VARCHAR(4000),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PLANNED', 'ACTIVE', 'COMPLETED')),
    archived_at TIMESTAMPTZ,
    archived_by_user_id UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT sprints_valid_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_sprints_project ON sprints(project_id, start_date DESC);

CREATE TABLE sprint_tasks (
    id UUID PRIMARY KEY,
    sprint_id UUID NOT NULL REFERENCES sprints(id) ON DELETE CASCADE,
    task_id UUID NOT NULL REFERENCES project_tasks(id) ON DELETE CASCADE,
    added_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sprint_tasks_sprint_task UNIQUE (sprint_id, task_id),
    CONSTRAINT uq_sprint_tasks_task UNIQUE (task_id)
);

ALTER TABLE notifications
    ADD COLUMN event_type VARCHAR(32) NOT NULL DEFAULT 'GENERAL',
    ADD COLUMN task_id UUID REFERENCES project_tasks(id) ON DELETE SET NULL,
    ADD COLUMN sprint_id UUID REFERENCES sprints(id) ON DELETE SET NULL;

CREATE INDEX idx_notifications_task ON notifications(task_id);
CREATE INDEX idx_notifications_sprint ON notifications(sprint_id);
