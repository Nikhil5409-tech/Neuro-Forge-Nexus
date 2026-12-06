# NeuroForge Nexus

NeuroForge Nexus is a role-based workspace for coordinating software delivery teams. It brings people, projects, tasks, and workspace notifications together in one application.

## Features

- Role-aware dashboards for administrators, project managers, developers, testers, and DevOps engineers
- Account registration, administrator approval, and account suspension
- Project assignment and acknowledgement
- Task assignment and developer responses
- Developer skills directory and in-app notifications

## Technology

- **Frontend:** Angular 22, TypeScript, RxJS
- **Backend:** Java 21, Spring Boot 3, Spring Security, Spring Data JPA
- **Database:** PostgreSQL, managed with Flyway migrations
- **Authentication:** JWT bearer tokens and BCrypt password hashing

## Repository structure

```text
NeuroForge-Nexus/
├── Main/                 # Latest integrated application
│   ├── frontend/
│   ├── backend/
│   └── README.md
├── Milestone-1/          # Separate first-milestone snapshot, when available
│   ├── Presentation/
│   ├── Source-Code/
│   ├── Documentation/
│   └── README.md
├── Milestone-2/
├── Milestone-3/
└── Milestone-4/
```

See [Main/README.md](Main/README.md) for setup and run instructions. The local organization helper copies the current application into `Main/`; it only populates Milestone-1 when given a distinct milestone source root, so a newer application snapshot is not silently labelled as historical. Milestone folders document where to add milestone-specific presentations, source, and documentation; no presentation files are included unless they already exist.

## Security

Set database credentials, the JWT signing secret, and bootstrap administrator credentials locally as environment variables. Do not commit credentials, `.env` files, generated dependencies, or build output.
