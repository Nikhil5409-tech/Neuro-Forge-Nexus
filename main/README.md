# NeuroForge Nexus — Unified Application

The `main` directory contains one Angular frontend and one Spring Boot API. The existing Milestone 1 application is the foundation for authentication, accounts, projects, tasks, and notifications; workspace, Kanban, sprint, membership, history, and lifecycle operations extend that application. The original `Milestone-1/` and `Milestone-2/` trees remain separate references and are not changed by this integration.

## Structure

- `frontend/` — Angular 22 standalone application, shared `/api` REST client, and role-aware workspace UI.
- `backend/` — Java 21 / Spring Boot 3.4.4 API with one application entry point and one JPA entity model.
- `backend/src/main/resources/db/migration/` — active Flyway migrations. V1 and V2 are the Milestone 1 baseline; V3 and V4 add workspace fields and tables.
- `database/reference/` — reference copies of milestone migration sources; not Flyway's active migration location.
- `documentation/INTEGRATION.md` — integrated architecture, API areas, roles, limitations, and validation status.

## Configuration and safe setup

The backend reads configuration from environment variables. No credentials are committed:

| Variable | Purpose | Default |
| --- | --- | --- |
| `DB_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/neuroforge` |
| `DB_USERNAME` | Database user | `postgres` |
| `DB_PASSWORD` | Database password | No default |
| `JWT_SECRET` | JWT signing secret (at least 32 random bytes) | Required |
| `JWT_EXPIRATION_MS` | JWT lifetime in milliseconds | `3600000` |
| `PORT` | API port | `8080` |
| `CORS_ALLOWED_ORIGIN` | Allowed browser origin | `http://localhost:4200` |
| `NEUROFORGE_ADMIN_EMAIL` | Optional bootstrap administrator email | Empty |
| `NEUROFORGE_ADMIN_PASSWORD` | Optional bootstrap administrator password | Empty |
| `NEUROFORGE_ADMIN_NAME` | Bootstrap administrator display name | `Workspace Administrator` |

For local development, set these values in the shell or a secrets manager; do not commit a populated environment file. Angular uses `proxy.conf.json` to forward `/api` to `http://localhost:8080`.

**Database operations are intentionally not part of this integration.** Hibernate is configured with `ddl-auto: validate`; Flyway is enabled and runs automatically when the backend starts. Do not start the backend against the shared database until the migration SQL, target database, and effective PostgreSQL schema/search path have been reviewed and explicitly approved. No migration or database connection was performed for this integration.

Once database setup and migration execution are separately authorized, the standard commands are:

```powershell
# frontend/
npm install
npm run build
npm test

# backend/
mvn test
mvn package
```

Starting the API is deliberately omitted here because its configured startup automatically invokes Flyway.

## Integrated functionality

- Milestone 1 account registration, approval, JWT authentication, role-aware project/task access, and notifications remain the foundation.
- Workspace task APIs add workflow status, assignment response, priority, reassignment, history, filters, and archival.
- Project APIs add membership, assignment history/response, lifecycle status, and soft archival.
- Sprint APIs add sprint CRUD/status, task membership, and progress calculations.
- The Angular app uses one `/api` base and the existing authentication session; it does not switch between milestone backends.

## Role workflows

- **Admin:** create projects, assign Project Managers, review users, and monitor all projects, tasks, assignees, Kanban boards, and sprint progress. Task and sprint views are read-only; task creation/assignment and sprint changes are rejected by backend authorization as well as hidden in the UI.
- **Project Manager:** manage tasks and sprints only in projects assigned to them after accepting the assignment. They can select approved developers manually; the directory and assignment controls display each developer's registered skills.
- **Developer:** view assigned tasks, respond to assignments, and make only the task-status transitions allowed by the existing workflow.
- **Tester and DevOps Engineer:** their roles remain available, but role-specific testing and delivery workflows are future work and are not represented as implemented.

See [documentation/INTEGRATION.md](./documentation/INTEGRATION.md) for role boundaries, API groups, migration notes, limitations, and the actual validation status.
