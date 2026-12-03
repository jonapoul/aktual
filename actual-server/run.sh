#!/usr/bin/env bash
# Usage: ./run.sh <password|openid|stop> [--lan [ip]]. Runs in the foreground; Ctrl+C stops it.
# --lan uses a network IP instead of localhost, so other devices can log in with OpenID. Without an
# IP it takes the one in certs/selfhost.crt, since devices only trust the cert at that address
set -euo pipefail
cd "$(dirname "$0")"

compose() { docker compose --profile '*' "$@"; }

cert_ip() {
  openssl x509 -in certs/selfhost.crt -noout -ext subjectAltName 2>/dev/null |
    grep -o 'IP Address:[0-9.]*' | cut -d: -f2 | grep -v '^127\.' | head -n 1
}

export ACTUAL_HOST=localhost
if [[ "${2:-}" == "--lan" ]]; then
  ACTUAL_HOST="${3:-$(cert_ip)}"
  if [[ -z "$ACTUAL_HOST" ]]; then
    echo "No IP given and none found in certs/selfhost.crt" >&2
    exit 1
  fi
fi

case "${1:-}" in
  password | openid)
    # Both use port 5006, so stop whatever is running first
    compose down --remove-orphans
    echo "Starting $1 server at https://$ACTUAL_HOST:5006"
    docker compose --profile "$1" up
    ;;
  stop) compose down --remove-orphans ;;
  *)
    echo "Usage: $0 <password|openid|stop> [--lan [ip]]" >&2
    exit 1
    ;;
esac
