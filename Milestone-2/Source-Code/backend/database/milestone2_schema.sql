-- REVIEW ONLY: consolidated Milestone 2 schema definition based on migrations V1-V4.
-- This script is intentionally non-idempotent and refuses an already populated
-- Milestone 2 schema. Review and verify the target database/schema before execution.
-- It does not create a database, create a schema, insert application data, or
-- modify objects outside the milestone2 schema.

BEGIN;

DO $preflight$
BEGIN
    IF current_database() <> 'neuroforge' THEN
        RAISE EXCEPTION 'Refusing to continue: this script is only for database neuroforge.';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_catalog.pg_namespace
        WHERE nspname = 'milestone2'
    ) THEN
        RAISE EXCEPTION 'Refusing to continue: schema milestone2 must already exist.';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM pg_catalog.pg_class AS rel
        JOIN pg_catalog.pg_namespace AS ns
          ON ns.oid = rel.relnamespace
        WHERE ns.nspname = 'milestone2'
          AND rel.relkind IN ('r', 'p', 'v', 'm', 'S')
          AND rel.relname::text = ANY (ARRAY[
              'users',
              'user_approvals',
              'projects',
              'project_assignments',
              'project_members',
              'tasks',
              'task_history',
              'notifications',
              'project_assignment_history',
              'sprints',
              'sprint_tasks',
              'flyway_schema_history'
          ]::text[])
    ) THEN
        RAISE EXCEPTION
            'Refusing to continue: Milestone 2 objects or Flyway history already exist in schema milestone2. Inspect and reconcile them; do not rerun this script.';
    END IF;
END
$preflight$;

CREATE TABLE milestone2.users (
    id UUID PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(30) NOT NULL
        CHECK (role IN ('ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER')),
    account_status VARCHAR(20) NOT NULL
        CHECK (account_status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE milestone2.user_approvals (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES milestone2.users(id) ON DELETE CASCADE,
    -- PENDING is an account state, not a recorded approval decision.
    decision VARCHAR(20) NOT NULL
        CHECK (decision IN ('APPROVED', 'REJECTED', 'SUSPENDED')),
    reviewed_by_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    reviewed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    note VARCHAR(1000)
);

CREATE TABLE milestone2.projects (
    id UUID PRIMARY KEY,
    name VARCHAR(140) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    start_date DATE NOT NULL,
    expected_end_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL
        CHECK (status IN ('PLANNED', 'ACTIVE', 'COMPLETED')),
    created_by_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMPTZ,
    archived_by_user_id UUID REFERENCES milestone2.users(id),
    CONSTRAINT projects_valid_dates CHECK (expected_end_date >= start_date)
);

CREATE TABLE milestone2.project_assignments (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES milestone2.projects(id) ON DELETE CASCADE,
    manager_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    assigned_by_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    response_status VARCHAR(20) NOT NULL
        CHECK (response_status IN ('ASSIGNED', 'ACCEPTED', 'DECLINED')),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at TIMESTAMPTZ,
    CONSTRAINT project_assignment_unique_manager UNIQUE (project_id, manager_user_id)
);

CREATE TABLE milestone2.project_members (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES milestone2.projects(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES milestone2.users(id),
    added_by_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    added_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT project_member_unique UNIQUE (project_id, user_id)
);

CREATE TABLE milestone2.tasks (
    id UUID PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    project_id UUID NOT NULL REFERENCES milestone2.projects(id),
    assignee_id UUID NOT NULL REFERENCES milestone2.users(id),
    created_by_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    priority VARCHAR(20) NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('TO_DO', 'IN_PROGRESS', 'DONE')),
    assignment_response_status VARCHAR(20) NOT NULL
        CHECK (assignment_response_status IN ('PENDING', 'ACCEPTED', 'DECLINED')),
    start_date DATE NOT NULL,
    due_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMPTZ,
    archived_by_user_id UUID REFERENCES milestone2.users(id),
    CONSTRAINT tasks_valid_dates CHECK (due_date >= start_date)
);

CREATE TABLE milestone2.task_history (
    id UUID PRIMARY KEY,
    task_id UUID NOT NULL REFERENCES milestone2.tasks(id),
    actor_user_id UUID NOT NULL REFERENCES milestone2.users(id),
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

CREATE TABLE milestone2.project_assignment_history (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES milestone2.projects(id),
    previous_manager_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    new_manager_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    assigned_by_user_id UUID NOT NULL REFERENCES milestone2.users(id),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE milestone2.sprints (
    id UUID PRIMARY KEY,
    name VARCHAR(140) NOT NULL,
    goal VARCHAR(1000),
    description VARCHAR(4000),
    project_id UUID NOT NULL REFERENCES milestone2.projects(id),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    archived_at TIMESTAMPTZ,
    archived_by_user_id UUID REFERENCES milestone2.users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sprints_status CHECK (status IN ('PLANNED', 'ACTIVE', 'COMPLETED')),
    CONSTRAINT chk_sprints_dates CHECK (end_date >= start_date)
);

CREATE TABLE milestone2.sprint_tasks (
    id UUID PRIMARY KEY,
    sprint_id UUID NOT NULL REFERENCES milestone2.sprints(id),
    task_id UUID NOT NULL REFERENCES milestone2.tasks(id),
    CONSTRAINT uq_sprint_tasks_task UNIQUE (task_id)
);

CREATE TABLE milestone2.notifications (
    id UUID PRIMARY KEY,
    recipient_id UUID NOT NULL REFERENCES milestone2.users(id) ON DELETE CASCADE,
    actor_id UUID NOT NULL REFERENCES milestone2.users(id),
    task_id UUID REFERENCES milestone2.tasks(id),
    event_type VARCHAR(32) NOT NULL,
    title VARCHAR(140) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sprint_id UUID REFERENCES milestone2.sprints(id),
    CONSTRAINT chk_notifications_exactly_one_parent CHECK (
        (task_id IS NOT NULL AND sprint_id IS NULL)
        OR (task_id IS NULL AND sprint_id IS NOT NULL)
    )
);

CREATE INDEX idx_users_status_created
    ON milestone2.users(account_status, created_at DESC);
CREATE INDEX idx_user_approvals_user_time
    ON milestone2.user_approvals(user_id, reviewed_at DESC);
CREATE INDEX idx_project_assignments_manager
    ON milestone2.project_assignments(manager_user_id, assigned_at DESC);
CREATE INDEX idx_project_members_user
    ON milestone2.project_members(user_id, added_at DESC);
CREATE INDEX idx_projects_created
    ON milestone2.projects(created_at DESC);
CREATE INDEX idx_projects_active_created
    ON milestone2.projects(created_at DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_tasks_project_created
    ON milestone2.tasks(project_id, created_at DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_tasks_assignee_created
    ON milestone2.tasks(assignee_id, created_at DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_tasks_priority_status
    ON milestone2.tasks(priority, status)
    WHERE archived_at IS NULL;
CREATE INDEX idx_task_history_task_time
    ON milestone2.task_history(task_id, occurred_at);
CREATE INDEX idx_notifications_recipient_time
    ON milestone2.notifications(recipient_id, created_at DESC);
CREATE INDEX idx_project_assignment_history_project_time
    ON milestone2.project_assignment_history(project_id, occurred_at DESC);
CREATE INDEX idx_sprints_project_status_dates
    ON milestone2.sprints(project_id, status, start_date)
    WHERE archived_at IS NULL;
CREATE INDEX idx_notifications_sprint_created
    ON milestone2.notifications(sprint_id, created_at DESC)
    WHERE sprint_id IS NOT NULL;

COMMIT;
