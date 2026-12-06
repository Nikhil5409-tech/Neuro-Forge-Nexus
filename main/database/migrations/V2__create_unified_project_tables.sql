CREATE TABLE projects (
    id UUID PRIMARY KEY,
    name VARCHAR(140) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    start_date DATE NOT NULL,
    deadline DATE NOT NULL,
    status VARCHAR(24) NOT NULL
        CHECK (status IN ('ASSIGNED', 'ACKNOWLEDGED', 'IN_PROGRESS', 'COMPLETED')),
    acknowledged BOOLEAN NOT NULL DEFAULT FALSE,
    assignment_status VARCHAR(20) NOT NULL DEFAULT 'ASSIGNED'
        CHECK (assignment_status IN ('ASSIGNED', 'ACCEPTED', 'DECLINED')),
    workspace_status VARCHAR(20) NOT NULL DEFAULT 'PLANNED'
        CHECK (workspace_status IN ('PLANNED', 'ACTIVE', 'COMPLETED')),
    archived_at TIMESTAMPTZ,
    manager_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_by_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    archived_by_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT projects_valid_dates CHECK (deadline >= start_date)
);

CREATE TABLE project_members (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    added_by_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    added_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_project_members_project_user UNIQUE (project_id, user_id)
);

CREATE TABLE project_assignment_history (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE RESTRICT,
    previous_manager_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    new_manager_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    changed_by_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    assignment_status VARCHAR(20) NOT NULL DEFAULT 'ASSIGNED'
        CHECK (assignment_status IN ('ASSIGNED', 'ACCEPTED', 'DECLINED')),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at TIMESTAMPTZ
);
