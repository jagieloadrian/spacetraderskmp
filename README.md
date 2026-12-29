# SpaceTradersKMP

A fleet management client for [SpaceTraders](https://spacetraders.io), a game played entirely through an HTTP API.
The project consists of a Kotlin backend and a Compose Multiplatform UI.

## Architecture

| Path | Content |
|------|---------|
| `SpaceTradersService` | Spring Boot 3.3 backend (WebFlux, coroutines, JPA). Exposes `/api/**` and forwards calls to the game API. |
| `SpaceTradersUI` | Compose Multiplatform 1.7 app for desktop (JVM) and web (wasmJs). |
| `.devops/postgres` | Docker Compose file with PostgreSQL and pgAdmin. |
| `docs` | Plan of a self-hosted game server and a copy of the 2.3.0 API specification. |

The service calls `https://api.spacetraders.io/v2` through a client that `openapi-generator` builds from
`SpaceTradersService/src/main/resources/specification/SpaceTraders.yml` during compilation. PostgreSQL stores the
registered agents and their tokens. The UI shows a splash screen and does not call the backend yet.

## Requirements

1. JDK 17.
2. Docker with Compose. The local database and the backend tests (Testcontainers) need it.

Gradle comes with the wrapper in each module.

## Running locally

Each block starts in the repository root.

Database, on port 5432, with pgAdmin on <http://localhost:5050>:

```bash
docker compose -f .devops/postgres/docker-compose.yml up -d
```

Backend, on <http://localhost:8080>, with Swagger UI on <http://localhost:8080/swagger-ui.html>:

```bash
cd SpaceTradersService
./gradlew bootRun
```

Desktop UI:

```bash
cd SpaceTradersUI
./gradlew :composeApp:run
```

Web UI. Port 8080 is also the backend port; when it is taken, the dev server picks another one and prints it:

```bash
cd SpaceTradersUI
./gradlew :composeApp:wasmJsBrowserDevelopmentRun
```

The database credentials in the Compose file and `application.yml` are for local use only. Do not expose the service
to a network: `/api/auth/*` returns agent tokens without authentication.

## Tokens

| Token | Source | Use |
|-------|--------|-----|
| `AccountToken` | Create an account on <https://my.spacetraders.io> and generate the token in its dashboard. | Only for `POST /register`, which creates an agent. |
| `AgentToken` | Returned when an agent is registered. Valid until the next server reset. | Pass it in the `token` header of the service endpoints that act for an agent. |

`POST /api/register` does not send an `AccountToken` yet, so the live game API rejects it. Until roadmap phase 1 is
done, create the agent in the dashboard and use its `AgentToken`. Never commit a token.

## Build and tests

```bash
cd SpaceTradersService
./gradlew build
```

```bash
cd SpaceTradersUI
./gradlew build
```

GitHub Actions runs both builds on every pull request and on every push to `main`.

## Project documents

1. [roadmap.md](roadmap.md): planned work by phase.
2. [PROJECT-STATUS.md](PROJECT-STATUS.md): completed work, decisions and next steps.
3. [docs/local-server-plan.md](docs/local-server-plan.md): plan of the self-hosted game server.
