# Logs, host metrics and alert notifications

The monitoring Compose stack also includes Loki + Grafana Alloy for Docker container logs, Node Exporter for host metrics, cAdvisor for container metrics, and Alertmanager for grouped alert delivery.

## Enable alert delivery

Set `ALERT_WEBHOOK_URL` in `.env` to a private Alertmanager-compatible webhook receiver URL. The compose service renders the template at startup. The receiver gets Alertmanager's JSON payload, including labels, annotations, and resolved notifications. Do not commit webhook URLs or tokens. Keep the receiver reachable only on a trusted network.

If no webhook receiver is configured, use the Alertmanager UI to inspect firing alerts; no email/chat destination is assumed or hard-coded.

## Logs

Grafana uses Loki as a second data source. Alloy discovers Docker containers through the Docker socket and forwards stdout/stderr logs to Loki. Access to the Docker socket is effectively host-root access: run this stack only on a trusted monitoring host and restrict access to the compose files and Grafana credentials.

## Host and container metrics

Node Exporter exposes host CPU, memory, disk and filesystem metrics to Prometheus. cAdvisor exposes per-container CPU and memory metrics. These services are internal to the Compose network and are not published on host ports by default.

## Limitations

This is a self-hosted Docker monitoring profile. It does not automatically collect metrics from Render-hosted services or logs from Render. For Render, configure a reachable private exporter/log forwarding agent or use Render's supported telemetry/export facilities. Do not expose exporter ports publicly.
