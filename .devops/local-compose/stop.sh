#!/bin/sh
cd "$(dirname "$0")" || exit 1
docker compose down && echo "The game is stopped. Your ships and credits are kept."
