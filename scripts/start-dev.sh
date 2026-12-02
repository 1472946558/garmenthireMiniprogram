#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUNTIME_DIR="$ROOT_DIR/.dev-runtime"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env.example}"
API_PORT="${DEV_API_PORT:-18085}"
API_BASE="http://127.0.0.1:${API_PORT}/api/v1"
mkdir -p "$RUNTIME_DIR"

if [[ ! -f "$ENV_FILE" ]]; then echo "ERROR env file not found: $ENV_FILE" >&2; exit 1; fi
set -a
source "$ENV_FILE"
set +a
API_PORT="${DEV_API_PORT:-$API_PORT}"
API_BASE="http://127.0.0.1:${API_PORT}/api/v1"

echo "[1/6] starting project MySQL services"
docker compose --env-file "$ENV_FILE" up -d mysql mysql-dev

wait_health() {
  local container="$1"
  for _ in $(seq 1 40); do
    local health
    health="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}unknown{{end}}' "$container" 2>/dev/null || true)"
    [[ "$health" == "healthy" ]] && return 0
    sleep 2
  done
  echo "ERROR MySQL health check timeout: $container" >&2
  docker logs --tail 80 "$container" >&2 || true
  return 1
}

wait_health garment-recruit-mysql-1
wait_health garment-recruit-mysql-dev-1

if lsof -nP -iTCP:"$API_PORT" -sTCP:LISTEN >/tmp/garment-port-check.$$ 2>/dev/null; then
  echo "ERROR port $API_PORT is already occupied; refusing to stop another project:" >&2
  cat /tmp/garment-port-check.$$ >&2
  rm -f /tmp/garment-port-check.$$
  exit 1
fi
rm -f /tmp/garment-port-check.$$

echo "[2/6] building Java 21 backend"
JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"
cd "$ROOT_DIR/server"
mvn -q -DskipTests package

echo "[3/6] starting Java backend on $API_PORT"
export MYSQL_URL="$MYSQL_DEV_URL"
export MYSQL_USERNAME="$MYSQL_DEV_USER"
export MYSQL_PASSWORD="$MYSQL_DEV_PASSWORD"
export SPRING_PROFILES_ACTIVE=prod
nohup java -jar target/garment-recruit-server-0.1.0-SNAPSHOT.jar --server.port="$API_PORT" \
  >"$RUNTIME_DIR/garment-recruit-server.log" 2>&1 </dev/null &
echo $! >"$RUNTIME_DIR/garment-recruit-server.pid"
echo "jar=$ROOT_DIR/server/target/garment-recruit-server-0.1.0-SNAPSHOT.jar" >"$RUNTIME_DIR/garment-recruit-server.meta"
echo "port=$API_PORT" >>"$RUNTIME_DIR/garment-recruit-server.meta"

echo "[4/6] waiting for Spring Boot health and running Flyway"
healthy=false
for _ in $(seq 1 45); do
  if curl --max-time 2 -fsS "http://127.0.0.1:${API_PORT}/actuator/health" >/dev/null; then
    healthy=true
    break
  fi
  sleep 2
done
if [[ "$healthy" != true ]]; then
  echo "ERROR Java backend did not become healthy on port $API_PORT" >&2
  tail -120 "$RUNTIME_DIR/garment-recruit-server.log" >&2 || true
  exit 1
fi

echo "[5/6] seeding isolated MySQL development database"
MYSQL_DEV_URL="$MYSQL_DEV_URL" MYSQL_DEV_USER="$MYSQL_DEV_USER" MYSQL_DEV_PASSWORD="$MYSQL_DEV_PASSWORD" "$ROOT_DIR/scripts/seed-dev-mysql.sh"

echo "[6/6] checking core APIs"
curl --max-time 5 -fsS "$API_BASE/categories" >/dev/null
curl --max-time 5 -fsS "$API_BASE/sites" >/dev/null
curl --max-time 5 -fsS "$API_BASE/posts?siteId=2&page=1&pageSize=20" >/dev/null

echo "development environment is ready"
echo "API_BASE=$API_BASE"
echo "LOG=$RUNTIME_DIR/garment-recruit-server.log"
echo "PID_FILE=$RUNTIME_DIR/garment-recruit-server.pid"
