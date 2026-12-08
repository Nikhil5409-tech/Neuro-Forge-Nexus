ALTER TABLE project_tasks
    ADD COLUMN story_points INTEGER NOT NULL DEFAULT 1;

ALTER TABLE project_tasks
    ADD CONSTRAINT project_tasks_story_points_range
    CHECK (story_points BETWEEN 1 AND 10);
