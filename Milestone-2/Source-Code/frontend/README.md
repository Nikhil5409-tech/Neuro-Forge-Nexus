# NeuroForge Nexus Milestone 2 Frontend

Independent Angular 22 application for the Milestone 2 Kanban board. It reads projects, sprints, and tasks from the Milestone 2 Spring Boot API. It does not create tasks or sprints and does not connect to PostgreSQL.

## Requirements and setup

Use Node.js supported by Angular 22 (`^22.22.3`, `^24.15`, or `^26.0`) with npm. From this directory:

```powershell
npm install
npm start
```

The app runs at `http://localhost:4200` and calls the API at `http://localhost:8081` by default. Update `src/environments/environment.ts` when the API is hosted elsewhere. Configure the backend's `M2_CORS_ALLOWED_ORIGIN` to match the frontend origin.

## Build and tests

```powershell
npm test
npm run build
```

The tests cover role-aware status transitions, the combined task filter request, and the backend status update contract.

## Kanban behavior

- Shows the three backend statuses: `TO_DO`, `IN_PROGRESS`, and `DONE`.
- Uses real project, sprint, and paginated task API responses with combined project, sprint, developer, priority, status, and search filters.
- Authenticates with the backend login API; the bearer token is kept in session storage and attached by an HTTP interceptor.
- Drag-and-drop is an enhancement; an accessible status selector provides the same action without dragging.
- Status changes are submitted to `PATCH /api/tasks/{taskId}/status`. The board only reflects the accepted server state, refreshes after each request, and retains/displays the failure if a transition is rejected.
- Assignment response is displayed independently from Kanban status. Authorization and transition validation remain backend responsibilities.
