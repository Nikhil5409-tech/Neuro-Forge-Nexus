# Milestone 2 Backend

Independent Java 21 / Spring Boot REST API for Milestone 2. Task management is implemented as an isolated module on top of the Phase 2 user and project foundation.

## Database isolation

Milestone 2 uses the existing PostgreSQL database named `neuroforge`, which is also used by Main and Milestone 1, but keeps its objects isolated in the pre-provisioned `milestone2` schema. Set `M2_DB_URL`, `M2_DB_USERNAME`, and `M2_DB_PASSWORD` in the process environment; the URL must target `neuroforge` and may select only `milestone2` (for example, `jdbc:postgresql://localhost:5432/neuroforge?currentSchema=milestone2`). The startup guard rejects other database names and attempts to override the schema search path.

Hibernate uses `milestone2` as its default schema, and the startup guard rejects any other Hibernate default schema. Flyway is limited to the single `milestone2` schema and this application's packaged migrations, uses the same validated datasource, and cannot create schemas. Startup rejects independent Flyway URL, credential, schema, migration-location, and initialization-SQL overrides. The schema must be provisioned out of band before the application is started; this application and its tests do not create or reset it.

Use a dedicated non-superuser login for Milestone 2 with `CONNECT` on `neuroforge` and only the required `USAGE`, `CREATE`, and migration-managed object DDL rights on `milestone2`. Do not grant it access to other schemas, or alter existing Main or Milestone 1 schema privileges as part of this setup. Since Flyway uses this same datasource, the login needs enough rights to apply this application's versioned migrations, but should not own or administer the PostgreSQL server.

Copy `.env.example` values into your local environment configuration, then replace every placeholder privately. Do not commit credentials or secrets. The PostgreSQL database itself must be provisioned separately.

## Authentication

Set `M2_JWT_SECRET` to at least 32 random bytes, and set the bootstrap administrator email, name, and unique password using the `M2_BOOTSTRAP_ADMIN_*` variables. The first administrator is created as an approved account only when the email is unused. If that email already belongs to a non-admin account, startup fails instead of changing its role. Public registration cannot create Admin accounts.

JWTs are stateless bearer tokens. Passwords are BCrypt-hashed. Account approval, role checks, project ownership, task visibility, and task assignment permissions are enforced by backend services as well as endpoint security rules.

## Foundation API

- `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/me`
- `GET /api/admin/users`, `PATCH /api/admin/users/{id}/status`, `PATCH /api/admin/users/{id}/role`
- `GET /api/projects`, `POST /api/projects`, `GET /api/projects/{id}`, `PUT /api/projects/{id}`, `DELETE /api/projects/{id}`
- `PATCH /api/projects/{id}/assignment-response`
- `PATCH /api/projects/{id}/status` with `{"status":"ACTIVE"}` or `{"status":"COMPLETED"}`; reopening a completed project uses `ACTIVE`.
- `PATCH /api/projects/{id}/manager` transfers project ownership to another approved Project Manager (Admin only).
- `POST /api/projects/{id}/members`, `DELETE /api/projects/{id}/members/{userId}`

Projects follow `PLANNED -> ACTIVE -> COMPLETED`; a completed project may be reopened to `ACTIVE`. Only an Admin or the assigned, accepting Project Manager may change status. Completion is rejected while any unarchived task is not `DONE`. Task creation, edits, reassignment, assignment responses, and status changes are blocked while a project is completed; completed tasks may still be archived. Project deletion is a soft archive, available only after completion; project, task, notification, and task-history records are retained.

## Task management API

- `POST /api/tasks` creates a task. Admins can create tasks for eligible projects; a Project Manager must own and have accepted the project assignment. The assigned user must be an approved Developer who is already a member of that project.
- `GET /api/tasks` lists tasks with pagination and optional `projectId`, `sprintId`, `assigneeId`, `priority`, `status`, `assignmentResponseStatus`, and `search` filters. Results include `sprintId` and `sprintName` when a task belongs to a non-archived sprint. Admins can see all active-project tasks; Project Managers are scoped to their assigned projects; Developers are scoped to their own assigned tasks and current project memberships. Maximum page size is 100.
- `GET /api/tasks/{taskId}` and `GET /api/tasks/{taskId}/history` return an authorized task and its chronological audit history.
- `PUT /api/tasks/{taskId}` updates task details, priority, and dates. `PUT /api/tasks/{taskId}/assignee` reassigns it.
- `POST /api/tasks/{taskId}/assignment-response` accepts `{"decision":"ACCEPTED"}` or `{"decision":"DECLINED"}`. This assignment response is independent of Kanban status.
- `PATCH /api/tasks/{taskId}/status` accepts `{"status":"TO_DO"}`, `{"status":"IN_PROGRESS"}`, or `{"status":"DONE"}`.
- `DELETE /api/tasks/{taskId}` archives the task; its audit history remains available to users with access.
- `GET /api/notifications` returns the signed-in user's notifications. `PATCH /api/notifications/{notificationId}/read` marks one of that user's notifications read.

The only task statuses are `TO_DO`, `IN_PROGRESS`, and `DONE`. Developers must accept an assignment before changing status; allowed transitions are `TO_DO` to `IN_PROGRESS`, `IN_PROGRESS` to `TO_DO` or `DONE`, and Project Manager reopening from `DONE` to `IN_PROGRESS`. Reassignment resets acceptance to `PENDING`.

Tasks may be created in `PLANNED` or `ACTIVE` projects, but not `COMPLETED` or archived projects. Removing a member is rejected while any unarchived task remains assigned to that developer, including completed tasks that a Project Manager could reopen. Reassign or archive those tasks first. After membership removal the developer cannot read task details/history, respond to assignments, or change task status. Role changes are rejected while the user's active project or task responsibilities remain; transfer manager assignments or clear developer memberships and task assignments first.

One notification is sent to the assignee for an edit that changes one or more task details, priority, or dates. No notification is sent for a no-op edit. Assignment, reassignment, status, archive, and response events retain their existing notification behavior. Notifications remain visible only to their recipient.

## Sprint management API

- `POST /api/sprints` creates a sprint in a project.
- `GET /api/sprints` lists authorized sprints with pagination and optional `projectId`, `status`, and text `search` filters. `GET /api/projects/{projectId}/sprints` provides the project-scoped equivalent.
- `GET /api/sprints/{sprintId}` returns sprint details and calculated progress; `GET /api/sprints/{sprintId}/progress` returns progress only.
- `PUT /api/sprints/{sprintId}` updates sprint name, goal, description, and dates.
- `PATCH /api/sprints/{sprintId}/status` accepts `{"status":"ACTIVE"}` or `{"status":"COMPLETED"}`.
- `GET /api/sprints/{sprintId}/tasks` lists associated tasks. Developers receive only task details for tasks assigned to them, preserving the task authorization policy.
- `POST /api/sprints/{sprintId}/tasks` with `{"taskId":"<uuid>"}` associates a same-project task; `DELETE /api/sprints/{sprintId}/tasks/{taskId}` removes the association.
- `DELETE /api/sprints/{sprintId}` archives the sprint and removes its task associations without deleting tasks or task history.

Sprint statuses are `PLANNED`, `ACTIVE`, and `COMPLETED`, with transitions `PLANNED -> ACTIVE -> COMPLETED`. Sprint end dates cannot precede start dates. Only Admins and the assigned Project Manager with an accepted project assignment can manage sprints. Approved project Developers can view sprint metadata and progress, but task details remain limited to their own assigned tasks.

Progress is calculated on the backend from current task associations and the existing `TO_DO`, `IN_PROGRESS`, and `DONE` task statuses; it is not stored as a second, potentially stale counter. The next sprint response or progress request therefore reflects any committed task-status or association change. Empty sprints report `0.00%`; completion requires zero unfinished tasks. A task can be associated with only one non-archived sprint at a time. A task can be moved by removing it from a planned or active sprint before adding it elsewhere; tasks in completed sprints are immutable. Planned or active sprints must be completed or archived before their project can be completed. Projects cannot be completed while unfinished tasks remain.

Sprint creation, activation, completion, and task association changes notify the other approved project manager and approved project members. The initiating user is excluded, and all notifications remain recipient-scoped. Sprint notification responses identify the sprint separately from task notifications.

## Kanban frontend

The independent Angular application is in `../frontend/`. It uses the authenticated project and task APIs, displays `TO_DO`, `IN_PROGRESS`, and `DONE` columns, and filters task listings by project, sprint, assignee, priority, status, and search. Status changes use `PATCH /api/tasks/{taskId}/status`; the API remains authoritative for role, assignment acceptance, and transition rules.

Run the frontend from `../frontend/` with Node.js compatible with Angular 22, then use `npm install`, `npm start`, `npm test`, or `npm run build`. Configure `M2_CORS_ALLOWED_ORIGIN=http://localhost:4200` for local development. The frontend does not connect to PostgreSQL or run migrations.

The task API, project lifecycle, and sprint management use only the isolated `milestone2` schema in the shared `neuroforge` database. `V1`, `V2`, and `V3` are immutable; sprint tables and sprint-aware notifications are introduced through `V4__create_sprint_management.sql`. Do not point this application at any other database or schema. Migrations run only when the application is started with the validated Milestone 2 configuration.

## Build and tests

From this directory, with Maven and Java 21 installed:

```powershell
mvn test
mvn verify
```

The unit tests use mocks and do not require a PostgreSQL connection. No database or Flyway migration is run by the test suite.
