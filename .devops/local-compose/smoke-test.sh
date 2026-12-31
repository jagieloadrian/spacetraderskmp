#!/usr/bin/env bash
set -euo pipefail

folder="$(cd "${1:?usage: smoke-test.sh <folder with start.sh>}" && pwd)"
export PORT="${PORT:-8099}" COMPOSE_PROJECT_NAME=spacetraders-smoke NO_BROWSER=1
url="http://localhost:$PORT"
cd "$folder"

finish() {
  status=$?
  [ "$status" -eq 0 ] || docker compose logs --tail 50
  docker compose down -v
  exit "$status"
}
trap finish EXIT

sh start.sh
curl -sf "$url/" | grep -qi "<html"
curl -sf -X POST -H "Content-Type: application/json" -d '{"symbol":"SMOKE","faction":"COSMIC"}' "$url/api/register" > /dev/null
curl -sf "$url/api/fleet" | grep -q "SMOKE-1"
curl -sf -X PUT -H "Content-Type: application/json" -d '{"task":"MINING"}' "$url/api/automation/bots/SMOKE-1" > /dev/null
sh stop.sh
sh start.sh
curl -sf "$url/api/fleet" | grep -q "SMOKE-1"
echo "The game starts, registers an agent, runs a bot and keeps the progress"
