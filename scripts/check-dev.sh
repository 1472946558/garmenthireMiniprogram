#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUNTIME_DIR="$ROOT_DIR/.dev-runtime"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env.example}"
set -a; source "$ENV_FILE"; set +a
API_PORT="${DEV_API_PORT:-18085}"
API_BASE="http://127.0.0.1:${API_PORT}/api/v1"

echo '--- docker services ---'
docker compose --env-file "$ENV_FILE" ps
echo '--- java process ---'
if [[ -f "$RUNTIME_DIR/garment-recruit-server.pid" ]]; then
  PID="$(cat "$RUNTIME_DIR/garment-recruit-server.pid")"
  ps -p "$PID" -o pid=,command= || true
else
  echo 'project Java PID file missing'
fi
echo '--- port ---'
lsof -nP -iTCP:"$API_PORT" -sTCP:LISTEN || true
echo '--- health and core APIs ---'
curl --max-time 5 -fsS "http://127.0.0.1:${API_PORT}/actuator/health"
printf '\n'
curl --max-time 5 -fsS "$API_BASE/categories"
printf '\n'
curl --max-time 5 -fsS "$API_BASE/sites"
printf '\n'
curl --max-time 5 -fsS "$API_BASE/posts?siteId=2&page=1&pageSize=20"
printf '\n'
