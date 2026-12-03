#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env.example}"
[[ -f "$ENV_FILE" ]] || { echo "ERROR env file not found: $ENV_FILE" >&2; exit 1; }
set -a; source "$ENV_FILE"; set +a
API_PORT="${DEV_API_PORT:-18085}"
API_BASE="http://127.0.0.1:${API_PORT}/api/v1"

echo "[1/4] starting isolated MySQL and Java backend containers"
docker compose --env-file "$ENV_FILE" up -d --build mysql-dev backend-dev

echo "[2/4] waiting for backend container health"
healthy=false
for _ in $(seq 1 60); do
  status="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}unknown{{end}}' garment-recruit-backend-dev-1 2>/dev/null || true)"
  if [[ "$status" == "healthy" ]]; then
    healthy=true
    break
  fi
  sleep 2
done
if [[ "$healthy" != true ]]; then
  echo "ERROR backend container did not become healthy" >&2
  docker compose --env-file "$ENV_FILE" logs --tail 120 backend-dev >&2 || true
  exit 1
fi

echo "[3/4] seeding isolated MySQL development database"
MYSQL_DEV_URL="$MYSQL_DEV_URL" MYSQL_DEV_USER="$MYSQL_DEV_USER" MYSQL_DEV_PASSWORD="$MYSQL_DEV_PASSWORD" "$ROOT_DIR/scripts/seed-dev-mysql.sh"

echo "[4/4] checking core APIs"
curl --max-time 5 -fsS "$API_BASE/categories" >/dev/null
curl --max-time 5 -fsS "$API_BASE/sites" >/dev/null
curl --max-time 5 -fsS "$API_BASE/posts?siteId=2&page=1&pageSize=20" >/dev/null

docker compose --env-file "$ENV_FILE" ps
echo "development environment is ready"
echo "API_BASE=$API_BASE"
echo "backend logs: docker compose --env-file $ENV_FILE logs -f backend-dev"
