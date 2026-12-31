#!/usr/bin/env bash
set -euo pipefail

prefix="${1?usage: package.sh <image prefix> <version> <new folder>}"
version="${2:?version is missing}"
out="${3:?folder is missing}"
source="$(cd "$(dirname "$0")" && pwd)"

mkdir "$out" "$out/space-traders"
for file in compose.yaml compose.official.yaml; do
  sed -E "s#(spacetraders-(local|server)):dev#$prefix\1:$version#" "$source/$file" > "$out/$file"
done
cp "$source"/{start.sh,stop.sh,start.bat,stop.bat,README.txt} "$out/compose.yaml" "$out/space-traders/"
chmod +x "$out"/space-traders/*.sh
(cd "$out" && zip -qr space-traders-game.zip space-traders && rm -r space-traders)
