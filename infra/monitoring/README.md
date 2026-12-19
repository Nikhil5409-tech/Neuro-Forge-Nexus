# NeuroForge Nexus monitoring stack

This folder provides a local Prometheus + Grafana stack for the Spring Boot backend.

## Backend endpoints

The backend exposes by default:
- `/actuator/health` — minimal health status
- `/actuator/info` — application information

When the explicit `monitoring` Spring profile is enabled, it additionally exposes `/actuator/prometheus` — Micrometer metrics in Prometheus format.

The metrics endpoint is disabled by default and is exposed only when the `monitoring` Spring profile is enabled. Use that profile for a trusted local monitoring network. Before enabling it in a hosted environment, restrict `/actuator/prometheus` at the ingress/firewall to the Prometheus scraper; do not expose it broadly to the public internet.

## Start locally

1. Start the backend on port 8080 with the `monitoring` Spring profile enabled (for example, set `SPRING_PROFILES_ACTIVE=monitoring`). The Prometheus endpoint is not exposed by the default application profile.
2. Copy `.env.example` to `.env` and set a unique strong `GRAFANA_ADMIN_PASSWORD`.
3. Run from this directory: `docker compose up -d`.
4. Open Prometheus at `http://localhost:9090`.
5. Open Grafana at `http://localhost:3000` and sign in using the credentials in `.env`.
6. The **NeuroForge Nexus - Backend Overview** dashboard is provisioned automatically.

For a remote backend, edit the target in `prometheus/prometheus.yml` to a network-reachable host and port. Enable the `monitoring` profile only after restricting the metrics path to the scraper through a private network, IP allowlist, or authenticated reverse proxy. Do not point a public Prometheus instance at an unrestricted metrics endpoint.

## Alert rules

Prometheus evaluates rules for:
- backend scrape target down for two minutes;
- JVM heap usage above 85% for five minutes;
- HTTP 5xx ratio above 5% for five minutes.

These rules are visible in Prometheus under **Alerts**. Notification delivery (email, Slack, etc.) requires an Alertmanager receiver configuration and credentials; no notification channel is configured by default.

## Scope and limitations

This stack monitors the Spring Boot process and HTTP/JVM metrics. It does not yet collect host/container CPU and memory, browser-side performance, application logs, or business-level deployment/rollback events. ELK/OpenSearch and Alertmanager delivery are separate follow-up integrations.

Blue-Green traffic switching is not included here. It requires two independently deployable application services plus a routing layer (load balancer, reverse proxy, or platform traffic-splitting feature). The current Render service integration targets a single configured service; adding a UI toggle without provisioning and validating both environments would be unsafe.
