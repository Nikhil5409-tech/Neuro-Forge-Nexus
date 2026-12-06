CREATE INDEX idx_users_status_created ON users(status, created_at DESC);
CREATE INDEX idx_user_approvals_user_time ON user_approvals(user_id, reviewed_at DESC);
CREATE INDEX idx_projects_manager_created ON projects(manager_id, created_at DESC);
CREATE INDEX idx_projects_active_workspace_status
    ON projects(workspace_status, created_at DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_project_members_user ON project_members(user_id, added_at DESC);
CREATE INDEX idx_project_assignment_history_project_time
    ON project_assignment_history(project_id, changed_at DESC);
CREATE INDEX idx_project_tasks_project_archived ON project_tasks(project_id, archived_at);
CREATE INDEX idx_project_tasks_assignee_created
    ON project_tasks(assignee_id, created_at DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_project_tasks_priority_status
    ON project_tasks(priority, workflow_status)
    WHERE archived_at IS NULL;
CREATE INDEX idx_project_tasks_workflow ON project_tasks(workflow_status);
CREATE INDEX idx_task_history_task_time ON task_history(task_id, occurred_at);
CREATE INDEX idx_sprints_project_status_dates
    ON sprints(project_id, status, start_date)
    WHERE archived_at IS NULL;
CREATE INDEX idx_sprint_tasks_project ON sprint_tasks(project_id);
CREATE INDEX idx_notifications_recipient_time ON notifications(recipient_id, created_at DESC);
CREATE INDEX idx_notifications_unread
    ON notifications(recipient_id, created_at DESC)
    WHERE is_read = FALSE;
CREATE INDEX idx_notifications_task ON notifications(task_id) WHERE task_id IS NOT NULL;
CREATE INDEX idx_notifications_sprint ON notifications(sprint_id) WHERE sprint_id IS NOT NULL;
