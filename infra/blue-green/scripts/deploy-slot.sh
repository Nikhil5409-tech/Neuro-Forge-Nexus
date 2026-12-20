#!/usr/bin/env bash
set -Eeuo pipefail

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 <blue|green> <image:tag>" >&2
  exit 2
fi

SLOT="$1"
IMAGE="$2"
case "$SLOT" in blue|green) ;; *) echo "Slot must be blue or green." >&2; exit 2;; esac
[[ -f .env ]] || { echo "Copy .env.example to .env and configure database and secrets first." >&2; exit 2; }
command -v docker >/dev/null

PREVIOUS="$(awk '/server / {gsub(/:8080;.*/, "", $2); gsub(/;/, "", $2); print $2; exit}' active/active-upstream.conf)"
[[ "$PREVIOUS" == "blue" || "$PREVIOUS" == "green" ]] || { echo "Cannot determine current active slot." >&2; exit 1; }
if [[ "$SLOT" == "$PREVIOUS" ]]; then
  echo "Refusing to redeploy the currently active slot ($SLOT). Deploy to the inactive slot to preserve traffic." >&2
  exit 1
fi

case "$SLOT" in
  blue) export BLUE_IMAGE="$IMAGE" ;;
  green) export GREEN_IMAGE="$IMAGE" ;;
esac

docker compose --profile "$SLOT" up -d --no-deps "$SLOT"

# Readiness is evaluated by the container-native Docker HEALTHCHECK.
# No HTTP probe is issued by this deployment script.
echo "Waiting for candidate $SLOT to become healthy..."
container_id="$(docker compose ps -q "$SLOT")"
[[ -n "$container_id" ]] || { echo "Candidate container was not created." >&2; exit 1; }
healthy=false
for attempt in $(seq 1 30); do
  health_status="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}missing{{end}}' "$container_id")"
  if [[ "$health_status" == "healthy" ]]; then
    healthy=true
    break
  fi
  if [[ "$health_status" == "unhealthy" || "$health_status" == "missing" ]]; then
    echo "Candidate container has no usable health check (status: $health_status)." >&2
    break
  fi
  sleep 5
done
if [[ "$healthy" != true ]]; then
  echo "Candidate $SLOT failed health validation; active traffic was not changed." >&2
  exit 1
fi

write_upstream() {
  local target="$1"
  cat > active/active-upstream.conf.tmp <<EOF
upstream active_backend {
  server $target:8080;
  keepalive 32;
}
EOF
  mv active/active-upstream.conf.tmp active/active-upstream.conf
  docker compose exec -T proxy nginx -t
  docker compose exec -T proxy nginx -s reload
}

write_upstream "$SLOT"
# Candidate health was verified before switching; nginx -t and a successful
# reload validate the router configuration without a clear-text shell probe.

echo "Traffic now routes to $SLOT ($IMAGE). Previous slot $PREVIOUS remains available for rollback."
