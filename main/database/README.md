# Unified PostgreSQL database

The integrated backend uses the existing `neuroforge` database and an isolated PostgreSQL schema named `neuroforge_unified`. The Milestone 1 and Milestone 2 reference migrations remain unchanged under `reference/`; the new history in `migrations/` is a fresh, unified history and is not compatible with either reference history as a direct continuation.

No database connection, schema creation, data copy, or migration was performed while preparing these files. Applying these migrations creates an empty schema; it does not import data from Main/M1 or Milestone 2. A separately reviewed data transfer plan is required before switching an existing deployment to the new schema.

## Architecture

The integrated Java model keeps the M1 table names and contracts, with separate columns for M2 workspace workflows. For example, `project_tasks.status` retains the M1 assignment/work status while `workflow_status` represents the Kanban state. The unified schema supports the five application roles: `ADMIN`, `PROJECT_MANAGER`, `DEVELOPER`, `TESTER`, and `DEVOPS_ENGINEER`.

The schema includes:

- User identity, account approval state, skills, and the M2-compatible `user_approvals` audit table.
- Projects with a current manager, assignment response, legacy and workspace lifecycle states, and archive metadata.
- Project membership and assignment history.
- Project tasks with assignment, workflow, archive, and task-history fields.
- Sprints, sprint-task associations, and notifications.

Foreign keys enforce that referenced users, projects, tasks, and sprints exist. The service layer additionally enforces approved-manager/developer roles and account states. A database trigger plus composite foreign keys prevents a task and sprint from different projects being associated. History and audit-user references restrict deletion; task/project/sprint archiving remains soft-delete behavior.

`user_approvals` and the extra assignment decision/timestamp fields on `project_assignment_history` preserve the M2 history shape for a future, explicitly approved data transfer. The current integrated Java model does not read or write approval-history rows or those extra assignment-history fields. `project_assignments` from M2 is not a second runtime table; its historical records require an explicit mapping into the unified assignment history.

## Migration sequence

| Version | Purpose |
| --- | --- |
| V1 | Users, skills, user-skill links, and user approval history |
| V2 | Projects, membership, and project assignment history |
| V3 | Tasks and task history |
| V4 | Sprints and same-project sprint-task integrity |
| V5 | Notifications |
| V6 | Query indexes |
| V7 | Task story points |
| V8 | Build records |
| V9 | Project repository URL |
| V10 | Project DevOps assignments |
| V11 | Project Tester assignments |
| V12 | Test cases |
| V13 | Test case links to tasks and developers |
| V14 | Test executions and bug reports |
| V15 | Repair test execution and bug report schema |
| V16 | Test execution status constraint correction |
| V17 | Project CI provisioning status |

The configured Flyway history table and all migration DDL are scoped to `neuroforge_unified`. The configured location is `main/database/migrations` (resolved relative to the backend working directory by default). This explicit location replaces the legacy `classpath:db/migration` location, whose V1–V4 files are left untouched and will not be selected by this configuration.

## Environment and access setup

Set `DB_HOST`, `DB_PORT`, `DB_USERNAME`, and `DB_PASSWORD` in the local environment. The JDBC database name is fixed in configuration as `neuroforge`; the schema is fixed as `neuroforge_unified`. There is no `DB_URL` override and no separate Flyway URL or credential. Flyway therefore uses Spring Boot's configured datasource. Credentials must come from an authorized application role with access to the target schema; no database role or password is created by these source changes.

Use [backend/.env.example](../backend/.env.example) only as a placeholder reference. Spring Boot does not load `.env` files automatically; export the values using the deployment's normal secret/environment mechanism. When using the default migration path, run the backend with `main/backend` as its working directory. Deployments that package the backend separately must set `NEUROFORGE_MIGRATIONS_DIR` to the reviewed migration directory.

## Safe setup and migration procedure

Do not run the migrations against a shared or production database until an owner has:

1. Confirmed the source schema(s) and approved a row-by-row M1/M2 data mapping.
2. Taken and verified a restorable backup.
3. Reviewed privileges for the application role and the new `neuroforge_unified` schema.
4. Reviewed the exact migration plan and approved an execution window.
5. Verified the target database and schema using a separately approved connection procedure.

Only after that approval should the DBA provision the schema/privileges as needed and the application owner run Flyway. From `main/backend`, with the approved environment values loaded, the normal `mvn spring-boot:run` startup invokes Flyway before the application starts; this command must not be run against the shared database until the migration plan is approved. Flyway `clean` is disabled. These migrations create new objects and indexes; they contain no `DROP`, `TRUNCATE`, or data-copy statements.

Rollback is not an automated destructive migration. Restore from the verified backup or execute a separately reviewed, non-destructive forward correction. Do not remove the new schema as a rollback shortcut.

## Known limitations

- The existing Main/M1 configuration does not name its PostgreSQL schema; its effective schema depends on server `search_path`. This design does not assume or modify it.
- The new schema starts empty. Existing user/project/task/history records remain in their current schemas until a separate data transfer is designed, approved, and tested.
- M2's `user_approvals` and project-assignment records are not fully represented in the current Java model. The database preserves an approval table and compatible assignment history fields, but runtime audit writes require future backend work.
- SQL was statically reviewed only; no PostgreSQL parser/server was used, and no migration was executed.
