# Project status

## Completed (2026-12-29, branch `feature-5/repo-cleanup`)

- Roadmap phase 0 finished: project README, `yarn.lock` tracked, `.fleet/` removed, `.idea/` untracked.
- `ConstantsTest` compares the module and mount groups with the enums generated from the API spec. The groups were correct; the TODO comment is gone.
- Local database starts again: `postgres:latest` became 18, which rejects the volume mount used in the Compose file.

## Completed (2026-11-04)

- CI migrated from GitLab CI to GitHub Actions: `.github/workflows/build.yml` (matrix: SpaceTradersService, SpaceTradersUI; `./gradlew build`). GitLab `.gitlab-ci.yml` files removed.
- `roadmap.md` added, then revised against official docs (getting-started, OpenAPI v2.3.0, rate limits, changelog): phases 0–8.

## Decisions

- Compose uses `postgres:16`, not 17: existing local volumes hold version 16 data. The local server plan uses 17 for its own new stack.
- `.idea/` is not shared; it was already listed in `.gitignore` but still tracked.
- `feature-5/repo-cleanup` is based on `feature-4/local-server-plan`, because the roadmap is not on `main` yet.

- Workflow triggers: push to `main` + every pull request (GitLab ran on every push).
- No Docker-in-Docker service: `ubuntu-latest` has Docker, Testcontainers works directly.
- Gradle caching via `gradle/actions/setup-gradle`, JDK 17 Temurin.

## Next steps

- Roadmap phase 1: update local spec v2.0.0 to v2.3.0 — `POST /register` now needs `AccountToken`, `PATCH /my/ships/{shipSymbol}/nav` response changed (both broken against live API).
- Roadmap phase 2: secure `/api/auth/*` (returns game tokens unauthenticated).
- Pin the `postgres` image used by Testcontainers (`TestcontainersConfiguration.kt`).
- First workflow run on GitHub has not been observed yet — check Actions tab after push.
