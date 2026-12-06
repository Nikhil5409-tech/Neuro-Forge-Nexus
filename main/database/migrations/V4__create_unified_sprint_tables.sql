CREATE TABLE sprints (
    id UUID PRIMARY KEY,
    name VARCHAR(140) NOT NULL,
    goal VARCHAR(1000),
    description VARCHAR(4000),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE RESTRICT,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PLANNED'
        CHECK (status IN ('PLANNED', 'ACTIVE', 'COMPLETED')),
    archived_at TIMESTAMPTZ,
    archived_by_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT sprints_valid_dates CHECK (end_date >= start_date),
    CONSTRAINT uq_sprints_id_project UNIQUE (id, project_id)
);

CREATE TABLE sprint_tasks (
    id UUID PRIMARY KEY,
    sprint_id UUID NOT NULL,
    task_id UUID NOT NULL,
    project_id UUID NOT NULL,
    added_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sprint_tasks_sprint_task UNIQUE (sprint_id, task_id),
    CONSTRAINT uq_sprint_tasks_task UNIQUE (task_id),
    CONSTRAINT fk_sprint_tasks_sprint
        FOREIGN KEY (sprint_id) REFERENCES sprints(id) ON DELETE RESTRICT,
    CONSTRAINT fk_sprint_tasks_task
        FOREIGN KEY (task_id) REFERENCES project_tasks(id) ON DELETE RESTRICT,
    CONSTRAINT fk_sprint_tasks_sprint_project
        FOREIGN KEY (sprint_id, project_id) REFERENCES sprints(id, project_id) ON DELETE RESTRICT,
    CONSTRAINT fk_sprint_tasks_task_project
        FOREIGN KEY (task_id, project_id) REFERENCES project_tasks(id, project_id) ON DELETE RESTRICT
);

CREATE FUNCTION neuroforge_unified.set_sprint_task_project_id()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    sprint_project_id UUID;
    task_project_id UUID;
BEGIN
    SELECT project_id
    INTO sprint_project_id
    FROM neuroforge_unified.sprints
    WHERE id = NEW.sprint_id;

    SELECT project_id
    INTO task_project_id
    FROM neuroforge_unified.project_tasks
    WHERE id = NEW.task_id;

    IF sprint_project_id IS NULL
       OR task_project_id IS NULL
       OR sprint_project_id <> task_project_id THEN
        RAISE EXCEPTION 'A sprint task and its sprint must belong to the same project.'
            USING ERRCODE = '23514';
    END IF;

    NEW.project_id := sprint_project_id;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_sprint_tasks_project_consistency
    BEFORE INSERT OR UPDATE
    ON sprint_tasks
    FOR EACH ROW
    EXECUTE FUNCTION neuroforge_unified.set_sprint_task_project_id();
