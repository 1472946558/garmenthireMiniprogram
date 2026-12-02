#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUNTIME_DIR="$ROOT_DIR/.dev-runtime"
PID_FILE="$RUNTIME_DIR/garment-recruit-server.pid"

if [[ ! -f "$PID_FILE" ]]; then echo "No project PID file; no Java process stopped."; exit 0; fi
PID="$(cat "$PID_FILE")"
if ! [[ "$PID" =~ ^[0-9]+$ ]]; then echo "ERROR invalid project PID file" >&2; exit 1; fi
if ps -p "$PID" -o command= | grep -q 'garment-recruit-server-0.1.0-SNAPSHOT.jar'; then
  kill "$PID"
  for _ in $(seq 1 20); do ps -p "$PID" >/dev/null 2>&1 || break; sleep 1; done
  echo "Stopped project Java process PID $PID"
else
  echo "PID $PID is not the recorded project JAR; refusing to stop it." >&2
  exit 1
fi
rm -f "$PID_FILE" "$RUNTIME_DIR/garment-recruit-server.meta"
