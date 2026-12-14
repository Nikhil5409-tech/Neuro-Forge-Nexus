# Milestone 3 — Automated Build, Testing and Quality Assurance

Milestone 3 is implemented in the integrated application under `main/`. This directory contains milestone-specific documentation and evidence; it is not a second copy of the production source tree.

## Scope

- GitHub Actions CI for the Java 21 / Spring Boot backend and Angular frontend.
- Backend Maven verification and frontend unit tests / production build.
- Test case authoring, role-based execution, execution history and bug reporting.
- Build-run ingestion and persisted build status in the application.
- Database migrations for testing and CI/CD capabilities.

## Canonical implementation

| Capability | Source |
| --- | --- |
| Backend API | `main/backend/` |
| Frontend application | `main/frontend/` |
| PostgreSQL migrations | `main/database/migrations/` |
| CI workflows | `.github/workflows/backend-build.yml` |
| Integration notes | `main/documentation/INTEGRATION.md` |

## Verification

The latest previously inspected master commit (`eec831a`) completed the backend pipeline with 30 tests passing and the frontend pipeline with 14 tests passing. Those results are baseline evidence, not evidence for changes made after that commit.

The quality-hardening changes are developed on `milestone-3-quality-hardening`. Their current verification status must be read from that branch's GitHub Actions runs before merge.

## Deliverables

- [Implementation and verification report](Documentation/IMPLEMENTATION-AND-VERIFICATION.md)
- Source remains in the canonical integrated application; avoid copying it into this folder because that would create competing versions.
