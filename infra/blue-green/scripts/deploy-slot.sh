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
command -v curl >/dev/null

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

# Candidate health traffic stays inside the isolated Docker bridge network.
# The post-switch HTTP probe uses the host loopback listener only; public TLS must
# terminate at the host edge proxy (see infra/blue-green/README.md).
NETWORK="neuroforge-bluegreen"
echo "Waiting for candidate $SLOT to become healthy..."
healthy=false
for attempt in $(seq 1 30); do
  if docker run --rm --network "$NETWORK" curlimages/curl:8.12.1 -fsS "http://$SLOT:8080/actuator/health" >/dev/null; then
    healthy=true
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
if ! curl --fail --silent --show-error --max-time 20 "http://127.0.0.1:${BLUEGREEN_HTTP_PORT:-8088}/actuator/health"; then
  echo "Post-switch health check failed; restoring $PREVIOUS." >&2
  write_upstream "$PREVIOUS"
  exit 1
fi

echo "Traffic now routes to $SLOT ($IMAGE). Previous slot $PREVIOUS remains available for rollback."
