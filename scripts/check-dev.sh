#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env.example}"
set -a; source "$ENV_FILE"; set +a
API_PORT="${DEV_API_PORT:-18085}"
API_BASE="http://127.0.0.1:${API_PORT}/api/v1"

echo '--- docker services ---'
docker compose --env-file "$ENV_FILE" ps
echo '--- backend health ---'
curl --max-time 5 -fsS "http://127.0.0.1:${API_PORT}/actuator/health"
printf '\n--- core APIs ---\n'
curl --max-time 5 -fsS "$API_BASE/categories"
printf '\n'
curl --max-time 5 -fsS "$API_BASE/sites"
printf '\n'
curl --max-time 5 -fsS "$API_BASE/posts?siteId=2&page=1&pageSize=20"
printf '\n'
