# Integrated Application and CI Guide

## Canonical application layout

The integrated product has one Angular 22 frontend in `main/frontend/`, one Java 21 / Spring Boot backend in `main/backend/`, and one PostgreSQL migration history in `main/database/migrations/`. Milestone 1 and Milestone 2 source snapshots are historical references; do not edit them to implement integrated application changes unless a task explicitly requires a historical correction.

The frontend proxy forwards `/api` requests to the backend during local development. The backend's JWT authentication and service-level role checks are authoritative. Hiding a control in Angular is not an authorization boundary.

## API areas

| Area | Routes / behavior |
| --- | --- |
| Authentication | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/me` |
| Administration | `/api/admin/users`; developer directory at `/api/developers` |
| Projects | `/api/projects`: project lifecycle, manager assignment/response, membership and assignment history |
| Tasks | `/api/tasks`: legacy task contract and paged workspace contract, assignment response, workflow state and history |
| Sprints | `/api/sprints`: create/list/update/status/archive, progress and task membership |
| Testing | `/api/test-cases`, `/api/test-executions`, `/api/bug-reports` |
| Notifications | `/api/notifications`: inbox and read operations |
| CI/CD | `/api/cicd/builds`: build history and protected GitHub run ingestion |

The legacy unpaged task contract and paged workspace task contract are intentional. Kanban workflow status remains separate from the legacy assignment/work status.

## Roles and testing access

- Admin: administrative operations and read-only project/task/sprint monitoring; can perform testing administration actions.
- Project Manager: manage work and sprints in projects assigned to them, subject to assignment acceptance.
- Developer: access assigned work and permitted workflow transitions; view testing records according to project membership/assignment.
- Tester: manage test cases and executions in projects to which they are assigned, and report/verify bugs according to the bug lifecycle.
- DevOps Engineer: view build records and status.

All access decisions are enforced in backend services and security configuration.

## Milestone 3 CI workflow

The single canonical GitHub Actions workflow is `.github/workflows/backend-build.yml`. It runs on pushes and pull requests targeting `master`, and on manual dispatch.

1. The start callback records workflow metadata when webhook configuration exists.
2. Backend job uses Temurin Java 21 and runs `mvn --batch-mode --no-transfer-progress clean verify` from `main/backend`.
3. Frontend job uses Node.js 22, installs the lockfile exactly with `npm ci`, runs the Angular production build and frontend unit tests from `main/frontend`.
4. Backend Surefire reports and frontend test console output are uploaded as artifacts, including when the corresponding job fails.
5. Completion callback reports the combined backend/frontend result even when either job fails or is cancelled.

The separate frontend-only workflow is intentionally not used; keeping one pipeline avoids duplicate frontend builds/tests for the same push.

The project-level CI workflow provisioned into linked repositories discovers Maven, Node and static-site roots below the repository root. It builds each outermost project root, so repositories that keep their backend and frontend in folders such as `backend/` and `frontend/` are supported without running the same nested Maven/npm workspace repeatedly. Webhook requests use bounded connection and total timeouts so an unavailable backend cannot hold a hosted job indefinitely.

### Build-history synchronization settings

For GitHub-hosted runners to persist run status in the application, configure:

- Repository variable `CICD_WEBHOOK_URL`, containing the publicly reachable HTTPS API base ending in `/api/cicd/builds`.
- Repository secret `CICD_WEBHOOK_SECRET`.
- Backend runtime environment variable `CICD_WEBHOOK_SECRET` with exactly the same value.

The backend must be reachable from GitHub-hosted runners. A developer's `localhost:8080` is not reachable from those runners. If settings are absent, callbacks are skipped with a warning while build/test jobs continue. If configured but the backend rejects or cannot receive a callback, the workflow exposes that integration failure in its logs.

The CI workflow verifies and builds code; it does not deploy the application. Deployment belongs to the deployment milestone.

## Database and migrations

The integrated backend is configured to use the `neuroforge_unified` schema and Flyway files from `main/database/migrations/` (relative to the backend working directory by default). The unified migration history is V1 through V17. The older reference migrations are not active for this application.

The unified schema starts empty. No existing M1/M2 rows are automatically imported. Read `main/database/README.md` before connecting the application to a shared or production database. Never run migrations without an approved backup, target-schema review, privileges review and migration window.

## Validation status

Validation must be read from the GitHub Actions run for the exact commit under review. A green run on an earlier commit is not evidence for later changes. The workflow artifacts contain backend Surefire reports and frontend test output. The application database and deployment environment are not modified by CI.
