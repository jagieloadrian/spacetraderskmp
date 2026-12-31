#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
(cd SpaceTradersUI && ./gradlew :composeApp:wasmJsBrowserDistribution -PbackendUrl=)
(cd SpaceTradersServer && ./gradlew jibDockerBuild)
(cd SpaceTradersService && ./gradlew jibDockerBuild -PlocalImage)
