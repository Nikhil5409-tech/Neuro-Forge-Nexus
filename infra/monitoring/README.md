# NeuroForge Nexus monitoring stack

The self-hosted monitoring stack combines Prometheus, Grafana, Alertmanager, Loki and Grafana Alloy, plus Node Exporter and cAdvisor.

## Backend metrics

The default Spring profile exposes only minimal health and info endpoints. Prometheus metrics are opt-in through the Spring monitoring profile. Start the backend with SPRING_PROFILES_ACTIVE=monitoring only on a trusted network where the metrics path is restricted to the scraper.

For a local development backend, use the existing backend environment and set SPRING_PROFILES_ACTIVE=monitoring. The scrape target defaults to host.docker.internal:8080 in prometheus/prometheus.yml.

## Secure Render backend metrics

The stack includes a separate HTTPS scrape job for the deployed Render backend. The endpoint is protected by a dedicated bearer token; it is not made public.

1. In the Render backend service, set `SPRING_PROFILES_ACTIVE=monitoring` so Spring exposes the Prometheus actuator endpoint, and add `PROMETHEUS_METRICS_TOKEN` with a long, randomly generated secret (at least 32 bytes of randomness). Keep it private and do not commit it.
2. Create `infra/monitoring/secrets/render_metrics_token` locally and put the exact same token in that file as a single line. Do not add quotes or a `Bearer ` prefix. The file is git-ignored.
3. Redeploy the backend on Render after setting the environment variable.
4. Restart the local monitoring stack after the backend deploys. Prometheus reads the token file for authenticated scrapes.

The original `neuroforge-backend` job remains for a local Spring Boot backend at `host.docker.internal:8080`. The `neuroforge-render-backend` job independently scrapes the hosted Render service over HTTPS.

## Start

1. Copy .env.example to .env.
2. Set a unique strong GRAFANA_ADMIN_PASSWORD.
3. Replace ALERT_WEBHOOK_URL with a private Alertmanager-compatible webhook receiver URL. Do not commit credentials or real webhook URLs.
4. From this directory, run docker compose up -d.
5. Open Grafana at http://localhost:3000, Prometheus at http://localhost:9090 and Alertmanager at http://localhost:9093.
6. Grafana provisions the NeuroForge Prometheus and Loki data sources and the Backend Overview dashboard automatically.

If ALERT_WEBHOOK_URL is empty, Alertmanager starts with a no-op receiver: firing alerts remain visible in its UI, but no notifications are delivered. Set a private webhook URL to enable delivery. The receiver gets firing and resolved Alertmanager JSON payloads.

## Included telemetry

- Spring Boot Actuator and Micrometer JVM/HTTP metrics.
- Node Exporter host CPU, memory, disk and filesystem metrics.
- cAdvisor container CPU and memory metrics.
- Grafana Alloy Docker stdout/stderr collection, forwarded to Loki.
- Prometheus alert rules for backend availability, JVM heap, HTTP 5xx, host CPU/memory/disk and container CPU/memory.
- Alertmanager grouping and webhook delivery for firing and resolved alerts.

The host and container exporters are internal to the Compose network and are not published on host ports. The Docker socket is mounted only into a restricted socket-proxy container with write methods disabled; Alloy connects to that proxy and does not receive the raw socket. The socket proxy still has privileged visibility into Docker metadata, so run this stack only on a trusted Docker host. Grafana, Prometheus and Alertmanager bind to localhost by default; use a private authenticated reverse proxy if remote access is required.

## Windows Docker Desktop note

The Node Exporter host-root bind mount intentionally uses read-only mode without `rslave` propagation (`/:/host:ro`). This avoids Docker Desktop/WSL2 mount-propagation startup errors. On Windows, Node Exporter and cAdvisor report the Linux VM/container environment provided by Docker Desktop; they should not be presented as complete native Windows host telemetry.

## Hosted services and limitations

This Compose profile targets a self-hosted Linux Docker host. Node Exporter and cAdvisor do not automatically expose Render host/container metrics. Alloy collects Docker container logs from the local host; it does not automatically retrieve Render logs. Use Render-supported telemetry/log export or a secured forwarding agent for those services.

The dashboard's localhost links are for a local deployment. If the stack is hosted remotely, replace them with the private monitoring URLs and do not expose the monitoring interfaces publicly.
