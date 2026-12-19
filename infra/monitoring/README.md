# NeuroForge Nexus monitoring stack

The self-hosted monitoring stack combines Prometheus, Grafana, Alertmanager, Loki and Grafana Alloy, plus Node Exporter and cAdvisor.

## Backend metrics

The default Spring profile exposes only minimal health and info endpoints. Prometheus metrics are opt-in through the Spring monitoring profile. Start the backend with SPRING_PROFILES_ACTIVE=monitoring only on a trusted network where the metrics path is restricted to the scraper.

For a local development backend, use the existing backend environment and set SPRING_PROFILES_ACTIVE=monitoring. The scrape target defaults to host.docker.internal:8080 in prometheus/prometheus.yml.

## Start

1. Copy .env.example to .env.
2. Set a unique strong GRAFANA_ADMIN_PASSWORD.
3. Replace ALERT_WEBHOOK_URL with a private Alertmanager-compatible webhook receiver URL. Do not commit credentials or real webhook URLs.
4. From this directory, run docker compose up -d.
5. Open Grafana at http://localhost:3000, Prometheus at http://localhost:9090 and Alertmanager at http://localhost:9093.
6. Grafana provisions the NeuroForge Prometheus and Loki data sources and the Backend Overview dashboard automatically.

If no valid alert webhook receiver is available, Alertmanager cannot start. Prometheus rules still evaluate and can be inspected in Prometheus, but notifications will not be delivered. The webhook receiver receives firing and resolved Alertmanager JSON payloads.

## Included telemetry

- Spring Boot Actuator and Micrometer JVM/HTTP metrics.
- Node Exporter host CPU, memory, disk and filesystem metrics.
- cAdvisor container CPU and memory metrics.
- Grafana Alloy Docker stdout/stderr collection, forwarded to Loki.
- Prometheus alert rules for backend availability, JVM heap, HTTP 5xx, host CPU/memory/disk and container CPU/memory.
- Alertmanager grouping and webhook delivery for firing and resolved alerts.

The host and container exporters are internal to the Compose network and are not published on host ports. The Docker socket is mounted into Alloy for container discovery and log collection; access to that socket is effectively privileged host access. Run this stack only on a trusted Docker host and restrict Grafana/Prometheus/Alertmanager ports with firewall rules or a private reverse proxy.

## Hosted services and limitations

This Compose profile targets a self-hosted Linux Docker host. Node Exporter and cAdvisor do not automatically expose Render host/container metrics. Alloy collects Docker container logs from the local host; it does not automatically retrieve Render logs. Use Render-supported telemetry/log export or a secured forwarding agent for those services.

The dashboard's localhost links are for a local deployment. If the stack is hosted remotely, replace them with the private monitoring URLs and do not expose the monitoring interfaces publicly.
