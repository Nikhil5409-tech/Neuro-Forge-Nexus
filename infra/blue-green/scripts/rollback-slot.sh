#!/usr/bin/env bash
set -Eeuo pipefail

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 <blue|green>" >&2
  exit 2
fi
TARGET="$1"
case "$TARGET" in blue|green) ;; *) echo "Slot must be blue or green." >&2; exit 2;; esac
[[ -f active/active-upstream.conf ]] || { echo "Active upstream config is missing." >&2; exit 2; }
# Health probes use the isolated Docker bridge and host loopback only.
# Public traffic must reach this proxy through the host's TLS-terminating edge proxy.
NETWORK="neuroforge-bluegreen"

docker run --rm --network "$NETWORK" curlimages/curl:8.12.1 -fsS "http://$TARGET:8080/actuator/health" >/dev/null || {
  echo "Rollback target $TARGET is not healthy; refusing to switch traffic." >&2
  exit 1
}
cat > active/active-upstream.conf.tmp <<EOF
upstream active_backend {
  server $TARGET:8080;
  keepalive 32;
}
EOF
mv active/active-upstream.conf.tmp active/active-upstream.conf
docker compose exec -T proxy nginx -t
docker compose exec -T proxy nginx -s reload
curl --fail --silent --show-error --max-time 20 "http://127.0.0.1:${BLUEGREEN_HTTP_PORT:-8088}/actuator/health"
echo "Traffic successfully rolled back to $TARGET."
