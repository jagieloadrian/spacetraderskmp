#!/bin/sh
cd "$(dirname "$0")" || exit 1
export PORT="${PORT:-8080}"
url="http://localhost:$PORT"

stop_with() {
  echo "$1" >&2
  exit 1
}

command -v docker > /dev/null || stop_with "Docker is missing. Install it from https://docs.docker.com/get-started/get-docker/ and try again."
docker info > /dev/null 2>&1 || stop_with "Docker does not answer. Start Docker Desktop, wait until it is ready and try again. On Linux check that your user may run docker."

echo "Starting the game. The first start downloads several hundred MB."
docker compose up -d --wait || stop_with "The game did not start. When port $PORT is taken, choose another one: PORT=8090 sh start.sh"

echo "The game is ready: $url"
[ -n "${NO_BROWSER:-}" ] && exit 0
for opener in xdg-open open; do
  command -v "$opener" > /dev/null && "$opener" "$url" > /dev/null 2>&1 && break
done
exit 0
