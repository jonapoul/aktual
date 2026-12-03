#!/usr/bin/env bash
# Usage: ./run.sh <password|openid|stop>. Runs in the foreground; Ctrl+C stops the server
set -euo pipefail
cd "$(dirname "$0")"

compose() { docker compose --profile '*' "$@"; }

case "${1:-}" in
  password | openid)
    # Both use port 5006, so stop whatever is running first
    compose down --remove-orphans
    echo "Starting $1 server at https://localhost:5006"
    docker compose --profile "$1" up
    ;;
  stop) compose down --remove-orphans ;;
  *)
    echo "Usage: $0 <password|openid|stop>" >&2
    exit 1
    ;;
esac
