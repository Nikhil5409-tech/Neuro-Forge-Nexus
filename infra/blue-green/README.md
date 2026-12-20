# NeuroForge Nexus Blue-Green deployment (self-hosted Docker)

This is a two-slot deployment pattern for a Docker host with an Nginx traffic router. It is separate from the existing Render single-service integration; it does not silently change or claim to control Render traffic.

## Prerequisites

- A Linux Docker host with Docker Compose v2, curl, and access to both published backend images.
- A PostgreSQL database reachable privately from both slots.
- Two independently tagged images (blue and green). The CI workflow publishes backend images to GitHub Container Registry on pushes to master, tagged with the commit SHA and latest. A self-hosted deployment host must authenticate to GHCR and pull the intended immutable SHA tag.
- A private network and TLS termination in front of Nginx for production. The Compose listener binds to 127.0.0.1 only; place a host-level TLS reverse proxy in front of it and proxy to 127.0.0.1:8088. Never publish the clear-text listener on a public interface.

## Configure

1. Copy .env.example to .env.
2. Set private database credentials, JWT secret, allowed frontend origin, and both image tags.
3. Start the proxy and initial blue slot:

   docker compose --profile blue up -d blue proxy

4. Confirm the initial route locally: curl http://127.0.0.1:8088/actuator/health. This loopback-only probe is not the public client endpoint.

## Deploy

From this directory, run:

    bash scripts/deploy-slot.sh green ghcr.io/nikhil5409-tech/neuroforge-nexus-api:<commit-sha>

The backend image defines a Docker HEALTHCHECK for the local Actuator health endpoint. The deployment script waits for the candidate container to report `healthy` through Docker's container metadata before switching the Nginx upstream. It then validates the Nginx configuration and reloads the proxy. The script itself does not send clear-text HTTP probes. Public access must use TLS at the host edge proxy. The previous slot remains running for rollback.

For the next release, deploy to blue with a new image tag.

## Roll back

    bash scripts/rollback-slot.sh blue

or

    ./scripts/rollback-slot.sh green

The rollback script reads the target container's Docker HEALTHCHECK status and refuses to route traffic unless it reports `healthy`.

## Database compatibility

Blue and green share the same database. Use backward-compatible expand/contract migrations: deploy additive schema changes first, keep both application versions compatible during the transition, and remove obsolete columns only after the old slot is retired. The current Flyway migrations must be reviewed for backward compatibility before production traffic switching.

## Security and limitations

- Keep .env, registry credentials, and TLS private keys out of Git.
- Restrict Nginx access and put TLS/authentication at the edge.
- The application health endpoint is minimal; add a separate readiness check for external dependencies before relying on it for production traffic.
- This is a self-hosted Docker/Nginx workflow. Render does not provide a traffic-split operation through the current integration, so these scripts do not change Render service routing.
- The deployment scripts are not yet invoked by the Developer dashboard. They are a safe operator-run deployment foundation until a secured self-hosted runner and per-project environment mapping are configured.
