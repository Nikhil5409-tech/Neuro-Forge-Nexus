# Unified Integration Notes

## Architecture

There is one Angular 22 application in `frontend/` and one Java 21 / Spring Boot 3.4.4 application in `backend/`. The Milestone 1 app remains the foundation for the shell, login/registration, JWT session, user/account model, and existing project/task contracts. Workspace capabilities are added to that model and served from the same `/api` backend. The frontend's `proxy.conf.json` forwards `/api` requests to the single backend at `localhost:8080`.

The canonical user and authentication model is Milestone 1's. The backend continues to enforce permissions and account approval; frontend role-aware navigation is not an authorization boundary.

## API areas

All protected routes require the existing bearer JWT. Request/response details and endpoint shapes are documented in [the backend README](../backend/README.md).

| Area | Routes / behavior |
| --- | --- |
| Authentication | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/me` |
| Administration | User listing/status/role under `/api/admin/users`; developer directory at `/api/developers` |
| Projects | `/api/projects`: existing project operations plus workspace lifecycle, manager response/reassignment, membership, assignment history, and project sprints |
| Tasks | `/api/tasks`: legacy unpaged Milestone 1 contract remains; paged requests select workspace fields and filters. Workspace operations include status, assignment response, reassignment, history, and archival |
| Sprints | `/api/sprints`: create/list/update/status/archive, progress, and task membership |
| Notifications | `/api/notifications`: existing inbox/read operations with workspace-related events |

The two task list contracts are intentional: requests without `page` preserve the legacy Milestone 1 response; requests with `page` return the workspace task page. Kanban status (`TO_DO`, `IN_PROGRESS`, `DONE`) is separate from the legacy task/assignment status.

## Role and permission boundaries

- **Admin:** account approvals and management, project creation and manager assignment, and read-only monitoring of tasks, assignees, Kanban boards, and sprint progress. Task and sprint mutations are rejected by backend service checks.
- **Project Manager:** manage tasks and sprints only in projects assigned to them and only after accepting the project assignment. Developer skills are shown for manual selection; automated skill matching is not implemented.
- **Developer:** access to assigned tasks, respond to task assignments, and perform permitted workflow transitions on assigned work.
- **Tester:** test cases, execution history, bug reporting, and fix verification are implemented in the testing workspace. **DevOps Engineer:** can view build records in the Build status view; GitHub Actions provides automated build/test execution and run logs.

The backend's controller/service authorization and account-status checks are authoritative; Angular control visibility is not the security boundary. Tester handoff remains future work because no such workflow is currently defined by the task status model.

## Milestone 3: automated build and testing

The repository workflow at `.github/workflows/backend-build.yml` is the GitHub Actions CI entry point. It runs on pushes to `master` and pull requests targeting `master`, using GitHub-hosted Ubuntu runners:

- Backend: Temurin Java 21 and Maven `clean verify`; Surefire reports are uploaded as a workflow artifact.
- Frontend: Node.js 22, `npm ci`, Angular production build, and `npm test -- --watch=false`; coverage output is uploaded when generated.
- Workflow/job status and failure logs are available in the repository Actions tab. A failed build or test fails the corresponding job and the overall workflow.
- The backend exposes `GET /api/cicd/builds` and `GET /api/cicd/builds/status/{status}` for Admin and DevOps Engineer users. Its `POST /start` and `POST /complete` ingestion endpoints require the `X-CICD-SECRET` header.
- The frontend Build status page reads persisted build records. The current GitHub-hosted workflow does not post to the local `localhost:8080` API; persisting hosted run results in the application requires a publicly reachable backend URL and a matching CI/CD secret. Until that is configured, GitHub Actions is the source of truth for each run.

This CI workflow builds and tests code; it does not deploy it. Deployment and runtime monitoring are Milestone 4.

## Database and migrations

The active Flyway location is `backend/src/main/resources/db/migration/`; `database/reference/` is not active. V1 and V2 are the Milestone 1 baseline copies. V3 adds workspace columns and tables and backfills the new task workflow fields from legacy task status. V4 adds project lifecycle and soft-archive columns. The migration sources are additive in intent; V3 alters the task-priority constraint and creates new workspace tables.

The backend configuration defaults the JDBC URL to database `neuroforge`, but does not explicitly set `spring.flyway.schemas`, `spring.flyway.default-schema`, or a JDBC `currentSchema`. Therefore, the effective schema depends on the PostgreSQL connection's schema/search-path configuration (commonly `public`, but it must be confirmed for the target connection). The integrated application has not been configured or verified to operate in the standalone Milestone 2 `milestone2` schema.

No PostgreSQL connection, application startup, migration, import, or data operation was performed. Existing Milestone 2 schema data has not been imported into the unified model. Before any authorized deployment, review the target DB/schema and migration SQL with the database owner; do not assume that applying these migrations is harmless merely because they are source changes.

## Known limitations and risks

- Existing records in the standalone Milestone 2 schema are not migrated or merged by this source integration.
- The database's effective schema/search path is not pinned in backend configuration. This must be resolved and reviewed before startup against a shared database because Flyway is enabled at startup.
- GitHub Actions run history is not yet synchronized automatically into the application database; hosted webhook synchronization requires an externally reachable backend and configured secret.
- API contract and permission behavior have not been verified against a running backend or PostgreSQL.
- The frontend and backend builds/tests could not be run with the available VS Code test/task facilities. VS Code reported no test items discovered for `app.spec.ts`; this is not a test pass or evidence that tests do not exist.

## Validation status

- Frontend diagnostics: no errors reported for the checked `app.ts` and `api.service.ts` files.
- Frontend unit tests: not executed; VS Code test discovery found no matching items for the requested spec file.
- Frontend production build: not executed; the task runner rejected the frontend path because it is outside the current workspace.
- Backend tests/build: not executed; no Maven command was run.
- Database and migrations: not run, by design.

The integration is source-level only and should not be described as build-verified or database-verified until the relevant commands have been run in the correct workspace after database approval.


### GitHub Actions → Build History synchronization

The workflow now has two callback stages:

1. `record-start` posts workflow metadata to `POST /api/cicd/builds/start` before the backend and frontend jobs run.
2. `record-completion` posts the final `SUCCESS`, `FAILURE`, or `CANCELLED` result to `POST /api/cicd/builds/complete`, even when a build job fails or is cancelled.

Both endpoints require the `X-CICD-SECRET` header. Configure the following before expecting records in the Build status page:

- Deploy the Spring Boot backend to a publicly reachable HTTPS address. A backend running only at `localhost:8080` on a developer's computer cannot receive requests from GitHub-hosted runners.
- Set the backend runtime environment variable `CICD_WEBHOOK_SECRET` to a strong random secret.
- In GitHub repository **Settings → Secrets and variables → Actions**, add repository variable `CICD_WEBHOOK_URL` with the base API URL, for example `https://YOUR-BACKEND-HOST/api/cicd/builds`.
- In the same settings page, add repository secret `CICD_WEBHOOK_SECRET` with exactly the same value as the backend environment variable. Never commit or paste the secret into source code or workflow YAML.

If either GitHub setting is missing, the callback step emits a warning and skips synchronization; the CI build and tests still run. If configured but the backend is unreachable or rejects the request, the callback step fails so the integration problem is visible in Actions logs.

After configuration, run the workflow and confirm that its run ID appears in the Admin/DevOps Build status page with the final status.