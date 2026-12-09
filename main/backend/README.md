# Unified backend API

The unified backend keeps Milestone 1 authentication, JWT handling, user/project/task entities, and the original API contracts. Milestone 2 workspace functionality is added to those models; there is still one Spring Boot application and one entity model.

Authenticated access requires an `APPROVED` account. The JWT filter enforces this for HTTP requests, and `CurrentUser.require()` repeats the check at the service boundary; approved administrators retain their existing access.

## Task contract

`GET/POST /api/tasks` and `PATCH /api/tasks/{taskId}/response` retain the Milestone 1 response shape and assignment-response behavior. Task responses now also include `workflowStatus`, `assignmentResponseStatus`, `startDate`, and `archived`. A paged workspace contract is selected by supplying `page` (for example `GET /api/tasks?page=0&size=100`); it uses the Milestone 2 `status` field as `TO_DO|IN_PROGRESS|DONE`, while unpaged requests retain the Milestone 1 list.

The unified Kanban workflow uses `workflowStatus` (`TO_DO`, `IN_PROGRESS`, `DONE`); the legacy `status` field remains the Milestone 1 assignment/work status. New routes are:

- `GET /api/tasks/{taskId}` and `GET /api/tasks/{taskId}/history`
- `PUT /api/tasks/{taskId}` to update title, description, priority, and dates
- Paged task results accept filters `projectId`, `assigneeId`, `priority`, `status`, `assignmentResponseStatus`, `search`, and `sprintId`
- `PUT /api/tasks/{taskId}/assignee` with `assigneeId` (also accepts `developerId`)
- `POST /api/tasks/{taskId}/assignment-response` with `decision: ACCEPTED|DECLINED`
- `PATCH /api/tasks/{taskId}/status` with `status: TO_DO|IN_PROGRESS|DONE`
- `DELETE /api/tasks/{taskId}` to archive a task

Task create accepts the existing `deadline` field and the Milestone 2 `dueDate` alias. `startDate` is optional and defaults to the project start date. Project create accepts both `deadline` and `expectedEndDate`.

## Projects and sprints

Task and sprint mutations are Project Manager-only. A manager must own the project and accept its assignment before managing its tasks or sprints. Administrators can read task/sprint monitoring data, but cannot create or mutate tasks or sprints. Developers can access only their assigned tasks and the status transitions permitted by the workflow.

Existing `GET/POST /api/projects` and `PATCH /api/projects/{projectId}/acknowledge` remain. Project responses additionally expose `expectedEndDate` and `assignmentStatus`, plus `workspaceStatus` (`PLANNED|ACTIVE|COMPLETED`) while preserving the original Milestone 1 `status`. Project lifecycle routes are `GET/PUT/DELETE /api/projects/{id}` and `PATCH /api/projects/{id}/status` with `{ "status": "PLANNED|ACTIVE|COMPLETED" }`. Project updates accept `name`, `description`, `startDate`, and `expectedEndDate` (also accepts `deadline`); delete archives the project and is restricted to administrators after completion. Lifecycle status changes are restricted to administrators and the accepted project manager; completion requires all active tasks and sprints to be complete.

Administrators can change a non-admin user's role with `PATCH /api/admin/users/{id}/role` and `{ "role": "PROJECT_MANAGER|DEVELOPER|TESTER|DEVOPS_ENGINEER" }`. Existing administrator roles cannot be assigned or changed. A role change is blocked while a user has active project assignments or memberships, or unfinished tasks.

Additional workspace routes:

- `PATCH /api/projects/{projectId}/assignment-response`
- `PUT` or `PATCH /api/projects/{projectId}/manager`
- `GET/POST /api/projects/{projectId}/members`; remove with `DELETE /api/projects/{projectId}/members/{userId}`
- `GET/POST /api/projects/{projectId}/tester-assignees`; remove with `DELETE /api/projects/{projectId}/tester-assignees/{userId}` (administrator only)
- `GET /api/projects/{projectId}/assignment-history`
- `GET /api/projects/{projectId}/sprints` is an alias for the project-filtered sprint list
- `GET/POST /api/sprints`, `GET/PUT /api/sprints/{sprintId}`
- `PATCH /api/sprints/{sprintId}/status`, `DELETE /api/sprints/{sprintId}`
- `GET /api/sprints/{sprintId}/progress` and `GET/POST /api/sprints/{sprintId}/tasks`
- `DELETE /api/sprints/{sprintId}/tasks/{taskId}`

The existing `/api/notifications` routes are retained. Assignment, reassignment, membership, task workflow, and sprint events add recipient-scoped notifications.

## Database and validation

Flyway's active location is `src/main/resources/db/migration`. V1 and V2 are unchanged Milestone 1 baselines; V3 adds workspace columns/tables and maps existing task state into separate workflow fields; V4 adds project lifecycle and soft-archive fields. Migrations were not executed as part of this integration. Do not start the backend or connect to a database as part of source validation.

The focused unit tests are database-free: `SprintProgressCalculatorTest`, `TaskWorkflowTransitionsTest`, `TaskServiceAuthorizationTest`, `SprintServiceAuthorizationTest`, `ProjectLifecycleTest`, `ProjectServiceTest`, and `AdminServiceTest`.
