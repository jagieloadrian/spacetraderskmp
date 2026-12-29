# Project status

## Completed (2026-12-29, branch `feature-6/api-2-3-0`)

- Roadmap phase 1 finished: the service uses the official 2.3.0 specification.
- `POST /api/register` sends the `AccountToken` from `SPACETRADERS_ACCOUNT_TOKEN` and reads the reset date from `GET /`. The `nextResetDate` parameter is gone.
- `PATCH /api/fleet/{shipId}/flight-mode` returns `{ nav, fuel, events }`.
- New endpoints: `GET`, `POST`, `DELETE /api/fleet/{shipId}/module` and `GET /api/market/supply-chain`.
- Game errors keep their status and expose the game message and `gameErrorCode`.
- Checked against the live API without a token: status, factions, systems, 401 and 404 errors. Registration and the endpoints that need an agent were tested only with MockServer.

## Completed (2026-12-29, branch `feature-5/repo-cleanup`)

- Roadmap phase 0 finished: project README, `yarn.lock` tracked, `.fleet/` removed, `.idea/` untracked.
- `ConstantsTest` compares the module and mount groups with the enums generated from the API spec. The groups were correct; the TODO comment is gone.
- Local database starts again: `postgres:latest` became 18, which rejects the volume mount used in the Compose file.

## Completed (2026-11-04)

- CI migrated from GitLab CI to GitHub Actions: `.github/workflows/build.yml` (matrix: SpaceTradersService, SpaceTradersUI; `./gradlew build`). GitLab `.gitlab-ci.yml` files removed.
- `roadmap.md` added, then revised against official docs (getting-started, OpenAPI v2.3.0, rate limits, changelog): phases 0–8.

## Decisions

- The client is generated from the unmodified file in `docs/reference`. The Gradle task `adaptSpec` adds the `Authorization` parameter and response names, so a new spec version needs no hand editing.
- `feature-6/api-2-3-0` is based on `feature-5/repo-cleanup`.
- Module installation and removal are checked locally first, which costs one extra game request per call.

- Compose uses `postgres:16`, not 17: existing local volumes hold version 16 data. The local server plan uses 17 for its own new stack.
- `.idea/` is not shared; it was already listed in `.gitignore` but still tracked.
- `feature-5/repo-cleanup` is based on `feature-4/local-server-plan`, because the roadmap is not on `main` yet.

- Workflow triggers: push to `main` + every pull request (GitLab ran on every push).
- No Docker-in-Docker service: `ubuntu-latest` has Docker, Testcontainers works directly.
- Gradle caching via `gradle/actions/setup-gradle`, JDK 17 Temurin.

## Next steps

- Register an agent with a real `AccountToken` once. The spec defines `ships` in the response but lists `ship` as required, so the real field name is unconfirmed.
- Roadmap phase 2: secure `/api/auth/*` (returns game tokens unauthenticated).
- Pin the `postgres` image used by Testcontainers (`TestcontainersConfiguration.kt`).
- First workflow run on GitHub has not been observed yet — check Actions tab after push.
