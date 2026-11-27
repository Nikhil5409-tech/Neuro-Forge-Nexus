# Main application

This folder contains the latest integrated NeuroForge Nexus application. The Angular frontend and Spring Boot backend are kept as separate projects with their original configurations.

## Prerequisites

- Node.js and npm
- Java 21 and Maven
- PostgreSQL

Create a PostgreSQL database and configure these environment variables locally before starting the backend:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/neuroforge'
$env:DB_USERNAME = '<your-local-database-user>'
$env:DB_PASSWORD = '<your-local-database-password>'
$env:JWT_SECRET = '<at-least-32-random-bytes>'
$env:NEUROFORGE_ADMIN_EMAIL = 'admin@example.test'
$env:NEUROFORGE_ADMIN_PASSWORD = '<a-unique-password-of-at-least-12-characters>'
```

Keep actual values private and out of source control. The bootstrap administrator is created on first startup only.

## Start the backend

From `Main`:

```powershell
mvn -f backend\pom.xml spring-boot:run
```

Flyway applies database migrations during startup. The API listens on port 8080 by default.

## Start the frontend

In a second terminal, from `Main\frontend`:

```powershell
npm install
npm start
```

Open `http://localhost:4200`. The Angular development proxy forwards `/api` requests to `http://localhost:8080`.
