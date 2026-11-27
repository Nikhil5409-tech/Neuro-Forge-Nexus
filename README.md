# NeuroForge Nexus

NeuroForge Nexus is a role-based software delivery workspace. Milestone 1 includes account registration and approval, role-aware dashboards, developer skills, project assignment, task responses and in-app notifications. Repository integrations, live CI/CD and advanced testing are intentionally out of scope.

## Architecture

- `src/`: Angular 22 standalone application, dashboard UI, typed REST client and JWT interceptor.
- `backend/`: Java 21 / Spring Boot REST API with layered controllers, services, repositories and JPA entities.
- `backend/src/main/resources/db/migration/`: Flyway PostgreSQL schema migrations.
- `proxy.conf.json`: forwards Angular `/api` requests to the local Spring Boot server.

## Prerequisites

- Node.js and npm
- Java 21 and Maven
- PostgreSQL

Create a PostgreSQL database named `neuroforge` (or set `DB_URL` to another database). In PowerShell, configure the backend environment before starting it:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/neuroforge'
$env:DB_USERNAME = 'postgres'
$env:DB_PASSWORD = '<your-local-postgres-password>'
$env:JWT_SECRET = '<at-least-32-random-bytes>'
$env:NEUROFORGE_ADMIN_EMAIL = 'admin@your-company.test'
$env:NEUROFORGE_ADMIN_PASSWORD = '<a-unique-password-of-at-least-12-characters>'
mvn -f backend\pom.xml spring-boot:run
```

The configured administrator is created on first startup only. Public registration does not accept the Admin role. Keep the JWT and database credentials outside source control, and use managed secrets plus HTTPS outside local development.

In another terminal:

```powershell
npm install
npm start
```

Open `http://localhost:4200`. Angular proxies API calls to `http://localhost:8080`; set `CORS_ALLOWED_ORIGIN` if the frontend is hosted on another origin. Flyway applies the schema on API startup.

## Milestone 1 workflow

1. A Project Manager, Developer, Tester or DevOps Engineer registers. New accounts start as `PENDING`; developers may provide comma-separated technical skills.
2. An Admin signs in using the configured bootstrap account and approves or rejects registrations under **Access requests**.
3. Admins create projects and assign them to approved Project Managers.
4. Project Managers acknowledge assigned projects, search approved developers by name or skill and create project tasks.
5. Developers accept or decline their own task assignments. The project manager receives an in-app notification.
6. Each role sees only the project/task data allowed by the API. Tester and DevOps dashboards are prepared for future milestone integrations.

## API outline

- `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/me`
- `GET /api/admin/users`, `PATCH /api/admin/users/{id}/status`
- `GET /api/developers`
- `GET /api/projects`, `POST /api/projects`, `PATCH /api/projects/{id}/acknowledge`
- `GET /api/tasks`, `POST /api/tasks`, `PATCH /api/tasks/{id}/response`
- `GET /api/notifications`, `PATCH /api/notifications/{id}/read`, `PATCH /api/notifications/read-all`

All endpoints other than registration and login require a bearer JWT. Passwords are BCrypt-hashed; project and task operations enforce ownership and role checks in the backend.
