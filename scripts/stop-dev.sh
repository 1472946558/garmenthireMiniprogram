#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env.example}"
[[ -f "$ENV_FILE" ]] || { echo "ERROR env file not found: $ENV_FILE" >&2; exit 1; }

docker compose --env-file "$ENV_FILE" stop backend-dev
echo "Stopped only the garment-recruit backend-dev container. MySQL containers remain available."
