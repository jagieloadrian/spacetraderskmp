#!/usr/bin/env bash
set -euo pipefail

file="${1:?usage: smoke-test.sh <compose file>}"
export PORT="${PORT:-8099}"
url="http://localhost:$PORT"
compose=(docker compose -p spacetraders-smoke -f "$file")

finish() {
  status=$?
  [ "$status" -eq 0 ] || "${compose[@]}" logs --tail 50
  "${compose[@]}" down -v
  exit "$status"
}
trap finish EXIT

"${compose[@]}" up -d
curl -sf --retry 60 --retry-delay 2 --retry-all-errors "$url/api/status" > /dev/null
curl -sf "$url/" | grep -qi "<html"
curl -sf -X POST -H "Content-Type: application/json" -d '{"symbol":"SMOKE","faction":"COSMIC"}' "$url/api/register" > /dev/null
curl -sf "$url/api/fleet" | grep -q "SMOKE-1"
curl -sf -X PUT -H "Content-Type: application/json" -d '{"task":"MINING"}' "$url/api/automation/bots/SMOKE-1" > /dev/null
echo "The game starts, registers an agent and runs a bot"
