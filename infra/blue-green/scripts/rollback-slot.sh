#!/usr/bin/env bash
set -Eeuo pipefail

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 <blue|green>" >&2
  exit 2
fi
TARGET="$1"
case "$TARGET" in blue|green) ;; *) echo "Slot must be blue or green." >&2; exit 2;; esac
[[ -f active/active-upstream.conf ]] || { echo "Active upstream config is missing." >&2; exit 2; }
# Readiness is evaluated by the target container's Docker HEALTHCHECK.
# This avoids issuing clear-text HTTP probes from the rollback script.
container_id="$(docker compose ps -q "$TARGET")"
[[ -n "$container_id" ]] || { echo "Rollback target container does not exist." >&2; exit 1; }
health_status="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}missing{{end}}' "$container_id")"
if [[ "$health_status" != "healthy" ]]; then
  echo "Rollback target $TARGET is not healthy (status: $health_status); refusing to switch traffic." >&2
  exit 1
fi
cat > active/active-upstream.conf.tmp <<EOF
upstream active_backend {
  server $TARGET:8080;
  keepalive 32;
}
EOF
mv active/active-upstream.conf.tmp active/active-upstream.conf
docker compose exec -T proxy nginx -t
docker compose exec -T proxy nginx -s reload
echo "Traffic successfully rolled back to $TARGET."
