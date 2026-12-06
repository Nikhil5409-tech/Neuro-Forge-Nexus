# Unified database schema design report

## Scope and safety

This design targets the integrated application under `main/`, the existing PostgreSQL database `neuroforge`, and the separately isolated schema `neuroforge_unified`. It does not change original M1/M2 source folders or reference migrations. No PostgreSQL connection, application startup, migration, schema creation, or data operation was performed.

The new history begins at V1 because it is a separate schema and history. It is not a continuation or concatenation of either milestone's Flyway history. Applying it creates an empty schema; existing M1/M2 data is not copied. A data transfer requires verified source schema names, explicit mapping, backup, review, and approval.

## M1 and M2 comparison

| Concern | M1 reference | M2 reference | Unified design |
| --- | --- | --- | --- |
| Users | `users` with `role`, `status`; `skills`, `user_skills` | `users` with `role`, `account_status`, timestamps; `user_approvals` | M1 entity column `status`; M2 approval history table retained |
| Projects | `projects` with one `manager_id`, `deadline`, legacy `status`, `acknowledged` | `projects` with `expected_end_date`, workspace `status`, `created_by_user_id`; separate `project_assignments` and `project_members` | Current manager and assignment response in `projects`; workspace state is separate; member and manager history tables |
| Tasks | `project_tasks` with M1 `status`, `deadline`, `priority` | `tasks` with Kanban `status`, `due_date`, `assignment_response_status`, archive fields; `task_history` | One `project_tasks` table retaining M1 status and adding workflow/response fields; `task_history` |
| Sprints | Not present | `sprints`, `sprint_tasks` | M2 sprint tables, with a same-project constraint |
| Notifications | `notifications` with user references and no task/sprint parent | `notifications` with task parent, later optional sprint parent and exactly-one-parent check | One table allows general notifications or one task/sprint parent, but not both |
| Version history | V1/V2 | V1–V4 | New V1–V6 history; avoids incompatible same-numbered histories |

### Overlap and differences

Overlapping tables are `users`, `projects`, and `notifications`; `project_members` and `task_history` also exist in the integrated model and M2. Their columns and semantics differ. M1 uses project/task table names `projects` and `project_tasks`; M2 uses `projects` and `tasks`. M1 project `status` is `ASSIGNED|ACKNOWLEDGED|IN_PROGRESS|COMPLETED`, while M2 project status is `PLANNED|ACTIVE|COMPLETED`. The integrated model preserves both through `status` and `workspace_status`. M1 task status (`ASSIGNED|ACCEPTED|REJECTED|IN_PROGRESS|COMPLETED`) is distinct from M2's Kanban state (`TO_DO|IN_PROGRESS|DONE`), so the unified task table stores both.

M1 priority has `URGENT`; M2 has `CRITICAL`. The unified check permits both. M1 user status was extended by V2 to add `SUSPENDED`; M2 calls the column `account_status`. The integrated entity expects `status`, with all four account values.

M2's separate project assignment table contains decision and response-time data not written by the integrated Java model. The unified `project_assignment_history` includes compatible decision/timestamp fields as additional database columns; the current Java history entity maps the manager IDs, actor, and changed timestamp only. M2 user approval history is retained in `user_approvals`, but there is no corresponding integrated JPA entity/service. Both limitations must be addressed before importing and relying on those audit records in the integrated application.

### Reference migration object inventory

The following inventory records the columns, keys, constraints, and indexes defined by the preserved reference migrations. Column types are included to make source differences explicit.

**M1 V1/V2**

| Table | Columns and keys | Constraints and indexes |
| --- | --- | --- |
| `users` | `id UUID PK`, `full_name VARCHAR(120)`, `email VARCHAR(254)`, `password_hash VARCHAR(100)`, `role VARCHAR(30)`, `status VARCHAR(20)`, `created_at TIMESTAMPTZ` | Unique email; role check for all five roles; status check is PENDING/APPROVED/REJECTED in V1 and adds SUSPENDED in V2; index `(status, created_at DESC)` |
| `skills` | `id UUID PK`, `name VARCHAR(80)` | Unique name |
| `user_skills` | `user_id UUID PK/FK`, `skill_id UUID PK/FK` | Composite PK; both FKs cascade on delete |
| `projects` | `id UUID PK`, `name VARCHAR(140)`, `description VARCHAR(4000)`, `start_date DATE`, `deadline DATE`, `status VARCHAR(24)`, `acknowledged BOOLEAN`, `manager_id UUID FK`, `created_by_id UUID FK`, `created_at TIMESTAMPTZ` | Status check ASSIGNED/ACKNOWLEDGED/IN_PROGRESS/COMPLETED; deadline must not precede start; indexes `(manager_id, created_at DESC)` |
| `project_tasks` | `id UUID PK`, `title VARCHAR(160)`, `description VARCHAR(4000)`, `priority VARCHAR(20)`, `status VARCHAR(20)`, `deadline DATE`, `project_id UUID FK`, `assignee_id UUID FK`, `created_by_id UUID FK`, `created_at TIMESTAMPTZ` | Project FK cascades on delete; priority LOW/MEDIUM/HIGH/URGENT; status ASSIGNED/ACCEPTED/REJECTED/IN_PROGRESS/COMPLETED; indexes `(assignee_id, created_at DESC)` and `(project_id)` |
| `notifications` | `id UUID PK`, `recipient_id UUID FK`, `actor_id UUID nullable FK`, `title VARCHAR(140)`, `message VARCHAR(1000)`, `is_read BOOLEAN`, `created_at TIMESTAMPTZ` | Recipient delete cascades; actor delete sets null; index `(recipient_id, created_at DESC)` |

**M2 V1–V4**

| Table | Columns and keys | Constraints and indexes |
| --- | --- | --- |
| `users` | `id UUID PK`, `full_name VARCHAR(120)`, `email VARCHAR(254)`, `password_hash VARCHAR(100)`, `role VARCHAR(30)`, `account_status VARCHAR(20)`, `created_at TIMESTAMPTZ`, `updated_at TIMESTAMPTZ` | Unique email; five-role and four-account-status checks; index `(account_status, created_at DESC)` |
| `user_approvals` | `id UUID PK`, `user_id UUID FK`, `decision VARCHAR(20)`, `reviewed_by_user_id UUID FK`, `reviewed_at TIMESTAMPTZ`, `note VARCHAR(1000) nullable` | Decision APPROVED/REJECTED/SUSPENDED; user FK cascades, reviewer FK restricts; index `(user_id, reviewed_at DESC)` |
| `projects` | `id UUID PK`, `name VARCHAR(140)`, `description VARCHAR(4000)`, `start_date DATE`, `expected_end_date DATE`, `status VARCHAR(20)`, `created_by_user_id UUID FK`, `created_at TIMESTAMPTZ`, `updated_at TIMESTAMPTZ`; V3 adds `archived_at TIMESTAMPTZ nullable`, `archived_by_user_id UUID nullable FK` | Date check; status PLANNED/ACTIVE/COMPLETED; created and active-project indexes |
| `project_assignments` | `id UUID PK`, `project_id UUID FK`, `manager_user_id UUID FK`, `assigned_by_user_id UUID FK`, `response_status VARCHAR(20)`, `assigned_at TIMESTAMPTZ`, `responded_at TIMESTAMPTZ nullable` | Unique `(project_id, manager_user_id)`; response ASSIGNED/ACCEPTED/DECLINED; project delete cascades; manager/assigner indexes |
| `project_members` | `id UUID PK`, `project_id UUID FK`, `user_id UUID FK`, `added_by_user_id UUID FK`, `added_at TIMESTAMPTZ` | Unique `(project_id, user_id)`; project delete cascades; index `(user_id, added_at DESC)` |
| `tasks` | `id UUID PK`, `title VARCHAR(160)`, `description VARCHAR(4000)`, `project_id UUID FK`, `assignee_id UUID FK`, `created_by_user_id UUID FK`, `priority VARCHAR(20)`, `status VARCHAR(20)`, `assignment_response_status VARCHAR(20)`, `start_date DATE`, `due_date DATE`, `created_at TIMESTAMPTZ`, `updated_at TIMESTAMPTZ`, `archived_at TIMESTAMPTZ nullable`, `archived_by_user_id UUID nullable FK` | Date check; priority LOW/MEDIUM/HIGH/CRITICAL; workflow TO_DO/IN_PROGRESS/DONE; response PENDING/ACCEPTED/DECLINED; active task and priority indexes |
| `task_history` | `id UUID PK`, `task_id UUID FK`, `actor_user_id UUID FK`, `event_type VARCHAR(32)`, `previous_value VARCHAR(5000) nullable`, `new_value VARCHAR(5000) nullable`, `description VARCHAR(1000) nullable`, `occurred_at TIMESTAMPTZ` | Event type check: CREATED, ASSIGNED, REASSIGNED, ASSIGNMENT_ACCEPTED, ASSIGNMENT_DECLINED, DETAILS_UPDATED, PRIORITY_CHANGED, DATES_CHANGED, STATUS_CHANGED, COMPLETED, REOPENED, ARCHIVED; task/time index |
| `project_assignment_history` | `id UUID PK`, `project_id UUID FK`, `previous_manager_user_id UUID FK`, `new_manager_user_id UUID FK`, `assigned_by_user_id UUID FK`, `occurred_at TIMESTAMPTZ` | Project/time index; added in V3 |
| `sprints` | `id UUID PK`, `name VARCHAR(140)`, `goal VARCHAR(1000) nullable`, `description VARCHAR(4000) nullable`, `project_id UUID FK`, `start_date DATE`, `end_date DATE`, `status VARCHAR(20)`, `archived_at TIMESTAMPTZ nullable`, `archived_by_user_id UUID nullable FK`, `created_at TIMESTAMPTZ`, `updated_at TIMESTAMPTZ` | Status PLANNED/ACTIVE/COMPLETED; end date must not precede start; active project/status/date index |
| `sprint_tasks` | `id UUID PK`, `sprint_id UUID FK`, `task_id UUID FK` | Unique `(sprint_id, task_id)` and unique `task_id`; added in V4 |
| `notifications` | `id UUID PK`, `recipient_id UUID FK`, `actor_id UUID FK`, `task_id UUID FK nullable`, `event_type VARCHAR(32)`, `title VARCHAR(140)`, `message VARCHAR(1000)`, `is_read BOOLEAN`, `created_at TIMESTAMPTZ`; V4 adds `sprint_id UUID FK nullable` | V4 requires exactly one of task/sprint; recipient/time and sprint/time indexes |

**Reference foreign-key targets and index inventory**

- M1: `user_skills.user_id -> users.id`, `user_skills.skill_id -> skills.id`; `projects.manager_id/created_by_id -> users.id`; `project_tasks.project_id -> projects.id`, `assignee_id/created_by_id -> users.id`; `notifications.recipient_id/actor_id -> users.id`. Indexes are `users(status, created_at DESC)`, `projects(manager_id, created_at DESC)`, `project_tasks(assignee_id, created_at DESC)`, `project_tasks(project_id)`, and `notifications(recipient_id, created_at DESC)`.
- M2: `user_approvals.user_id/reviewed_by_user_id -> users.id`; `projects.created_by_user_id -> users.id`; `project_assignments.project_id -> projects.id`, `manager_user_id/assigned_by_user_id -> users.id`; `project_members.project_id -> projects.id`, `user_id/added_by_user_id -> users.id`; `tasks.project_id -> projects.id`, `assignee_id/created_by_user_id/archived_by_user_id -> users.id`; `task_history.task_id -> tasks.id`, `actor_user_id -> users.id`; `project_assignment_history.project_id -> projects.id`, manager/assigner columns -> users.id; `sprints.project_id -> projects.id`, `archived_by_user_id -> users.id`; `sprint_tasks.sprint_id -> sprints.id`, `task_id -> tasks.id`; notification recipient/actor -> users.id and task/sprint -> their respective tables.
- M2 indexes: `users(account_status, created_at DESC)`, `user_approvals(user_id, reviewed_at DESC)`, `project_assignments(manager_user_id, assigned_at DESC)`, `project_members(user_id, added_at DESC)`, `projects(created_at DESC)`, `tasks(project_id, created_at DESC) WHERE archived_at IS NULL`, `tasks(assignee_id, created_at DESC) WHERE archived_at IS NULL`, `tasks(priority, status) WHERE archived_at IS NULL`, `task_history(task_id, occurred_at)`, `notifications(recipient_id, created_at DESC)`, V3 `projects(created_at DESC) WHERE archived_at IS NULL` and `project_assignment_history(project_id, occurred_at DESC)`, and V4 `sprints(project_id, status, start_date) WHERE archived_at IS NULL` and `notifications(sprint_id, created_at DESC) WHERE sprint_id IS NOT NULL`.

The active integrated backend migration folder is a separate working history: its V1/V2 are the M1 baseline and its V3/V4 add the integrated workspace tables and columns. That active V1–V4 history is also left unchanged and is excluded by the new explicit filesystem migration location.

## Integrated entity-to-table map

| Java entity | Table | Key relationship and enum mapping |
| --- | --- | --- |
| `User` | `users` | UUID id; `Role` and `AccountStatus` stored as strings |
| `Skill` | `skills` | UUID id; unique name |
| `User.skills` | `user_skills` | Composite `(user_id, skill_id)` key |
| `Project` | `projects` | Manager, creator, optional archiver; legacy, assignment, and workspace statuses stored as strings |
| `ProjectMember` | `project_members` | Project/user/adder FKs; one membership per project/user |
| `ProjectAssignmentHistory` | `project_assignment_history` | Project, previous/current manager, actor; extra M2-compatible assignment fields are not entity-mapped |
| `ProjectTask` | `project_tasks` | Project, assignee, creator, optional archiver; M1 status, priority, workflow and response enums stored as strings |
| `TaskHistory` | `task_history` | Task FK, optional actor, event and value details |
| `Sprint` | `sprints` | Project and optional archiver; sprint status stored as a string |
| `SprintTask` | `sprint_tasks` | Sprint/task association; extra project key is trigger-populated for composite integrity |
| `Notification` | `notifications` | Recipient, optional actor/task/sprint; event type is a string |

Repositories query these same entities/tables. No runtime entity exists for `user_approvals`; it is retained for M2 approval-history compatibility.

## Unified constraints and integrity

- UUID primary keys and foreign keys connect users, projects, project tasks, sprints, notifications, and histories.
- Unique constraints preserve email/skill uniqueness, membership uniqueness, and one sprint per task.
- Check constraints cover all enum values, valid date ranges, and prevent a notification from referring to both a task and a sprint. Both parent references may be absent for general/project notifications used by M1.
- Composite foreign keys and a trigger ensure that a task associated with a sprint belongs to the same project, including direct database writes.
- Project manager/developer approval and role rules remain service-layer checks; database FKs ensure referenced rows exist.
- History rows and audit-user references restrict deletion of referenced records; the application continues to use archive timestamps rather than hard deletes.
- Indexes support user/project/task/sprint/notification repository filters and sort orders.

## Migration/configuration plan

The sequence is documented in [the database README](../database/README.md): V1 identity/skills/approval history, V2 projects/membership/assignment history, V3 tasks/history, V4 sprints and cross-project integrity, V5 notifications, V6 indexes.

`application.yml` fixes the JDBC database name to `neuroforge`, Hibernate's default schema and both Flyway schema properties to `neuroforge_unified`, and points Flyway explicitly at `main/database/migrations`. No Flyway-specific URL/user/password is configured, so Flyway uses the same validated Spring datasource. Hibernate uses `ddl-auto: validate`; Flyway clean is disabled. Credentials are environment-only.

The active classpath M1 V1–V4 files and the M1/M2 reference migration files remain unchanged. The configured filesystem location prevents the active classpath history from being selected by this configuration.

## Remaining work and approval gates

1. Verify Main/M1's actual schema and M2's `milestone2` schema through an approved inventory process. The Main configuration has no explicit schema setting and uses the server `search_path`.
2. Decide how to resolve multiple M2 manager assignment records into the unified current `projects.manager_id`, preserving their complete decision history.
3. Add runtime approval-history mapping if the unified application must read/write M2 approval records.
4. Prepare and independently review a non-destructive data transfer, including duplicate email/UUID and enum conversions.
5. Back up, verify restore, confirm role grants, and obtain explicit approval before any connection or migration.

No migration has been run. There is no claim of PostgreSQL parser validation. Backend tests could not be executed in this environment; the PowerShell launcher was unavailable and VS Code test discovery found no matching Java test items.
