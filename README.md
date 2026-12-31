# SpaceTradersKMP

A fleet management client for [SpaceTraders](https://spacetraders.io), a game played entirely through an HTTP API.
The project consists of a Kotlin backend and a Compose Multiplatform UI.

## Quick start

You need only [Docker](https://docs.docker.com/get-started/get-docker/).

1. Download `compose.yaml` from the [latest release](https://github.com/jagieloadrian/spacetraderskmp/releases/latest).
2. In the folder with the file run `docker compose up -d`.
3. Open <http://localhost:8080>, press "Start" and choose a callsign.

The whole game runs on your computer, on the project's own [game server](#own-game-server). You need no account on
spacetraders.io and, once the images are downloaded, no internet connection.

`docker compose down` stops the game and keeps your data; `docker compose down -v` also deletes it and the next start
gives a new game. These variables can be set before `docker compose up -d`:

| Variable | Default | Meaning |
|----------|---------|---------|
| `PORT` | `8080` | Port of the page. |
| `TIME_SCALE` | `10` | How many times faster than the official game flights, cooldowns and markets run. |
| `SEED` | `1` | Number from which the universe is built. It is read when a new game starts. |
| `ADMIN_TOKEN` | empty | Turns on the [admin commands](#own-game-server). |

This edition has no sign-in, so it answers only requests from the same computer. Do not publish its port to a network;
for that use the [server stack](#docker-compose).

To play the official game at spacetraders.io the same way, use `compose.official.yaml` from the release:
`docker compose -f compose.official.yaml up -d`. The page then first asks for the [account token](#tokens). Both editions
use port 8080 by default and keep separate data.

To build the same thing from the sources (JDK 21):

```bash
(cd SpaceTradersUI && ./gradlew :composeApp:wasmJsBrowserDistribution -PbackendUrl=)
(cd SpaceTradersServer && ./gradlew jibDockerBuild)
(cd SpaceTradersService && ./gradlew jibDockerBuild -PlocalImage)
docker compose -f .devops/local-compose/compose.yaml up -d
```

## Architecture

| Path | Content |
|------|---------|
| `SpaceTradersService` | Spring Boot 4 backend (WebFlux, coroutines, JPA). Exposes `/api/**` and forwards calls to the game API. |
| `SpaceTradersServer` | Own game server (Ktor, Exposed) with the API of SpaceTraders 2.3.0. |
| `SpaceTradersUI` | Compose Multiplatform app for desktop (JVM) and web (wasmJs). |
| `.devops/postgres` | Docker Compose file with PostgreSQL and pgAdmin. |
| `.devops/local-compose` | Docker Compose files for playing on one computer, on the own server or on the official one. |
| `.devops/stack-compose` | Docker Compose file for a server, with sign-in. |
| `docs` | Plan of the own game server and a copy of the 2.3.0 API specification. |

The service calls `https://api.spacetraders.io/v2` through a client that `openapi-generator` builds during compilation
from the unmodified official specification in `docs/reference/SpaceTraders-2.3.0.json`. The Gradle task `adaptSpec` first
adds the `Authorization` header parameter and names the responses after
`SpaceTradersService/specification/response-names.properties`. A new operation needs a line in that file. PostgreSQL
stores the registered agents and their tokens. The UI talks only to this service: registration,
contracts, fleet, extraction, markets, shipyards and maps of the systems and the galaxy. It speaks English and Polish.
The language menu in the top bar also turns the animations off.

## Own game server

`SpaceTradersServer` answers all 59 operations of the 2.3.0 specification under `/v2`. A test calls each of them and
compares the answer with the official specification. The universe is built from a seed; the state is kept in PostgreSQL,
in the schema `game_server`.

Error codes, flight times, cooldowns and the prices of the starting system were measured on the official server. Other
numbers are estimates, so a strategy tuned here can give other results there.
[The comparison](docs/official-comparison.md) lists both.

| Variable | Default | Meaning |
|----------|---------|---------|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | required | PostgreSQL connection. |
| `ST_ACCOUNT_TOKEN` | required | Token that allows the registration of an agent. |
| `ST_ADMIN_TOKEN` | empty | Turns on `/admin`. Without it the routes do not exist. |
| `ST_SEED` | `1` | Seed of the universe. |
| `ST_SYSTEMS` | `50` | Number of systems, at least 10. |
| `ST_TIME_SCALE` | `1` | Speed of flights, cooldowns and markets. Contract deadlines and the reset use real time. |
| `ST_RESET_DAYS` | `7` | Days between resets. The local edition uses 365. |

Admin commands, here for the local edition started with `ADMIN_TOKEN=secret`:

```bash
docker compose exec server curl -X POST -H "Authorization: Bearer secret" "http://localhost:8080/admin/reset?seed=5"
docker compose exec server curl -X POST -H "Authorization: Bearer secret" -d '{"credits": 100000}' \
  http://localhost:8080/admin/agents/CALLSIGN/credits
```

A reset removes all agents. Without `seed` it takes a random one.

## Requirements

1. JDK 21. Gradle itself also starts on 17 and then looks for an installed 21.
2. Docker with Compose. The local database and the backend tests (Testcontainers) need it.

Gradle comes with the wrapper in each module.

## Running locally

Each block starts in the repository root.

Database, on port 5432, with pgAdmin on <http://localhost:5050>:

```bash
docker compose -f .devops/postgres/docker-compose.yml up -d
```

Backend, on <http://localhost:8080>, with Swagger UI on <http://localhost:8080/swagger-ui.html>. The account token is
needed only for registration, see [Tokens](#tokens). The variable is optional, the UI also asks for the token:

```bash
cd SpaceTradersService
export SPACETRADERS_ACCOUNT_TOKEN=<account token>
./gradlew runLocal
```

`runLocal` signs in the fixed user from `.devops/application-local.yaml`, so requests need no token. The code behind it
lives in the source set `local` and is not part of the application jar. Never expose this mode to a network.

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

The UI takes its settings at build time, from `SpaceTradersUI/gradle.properties` or `-P` options:

| Property | Default | Meaning |
|----------|---------|---------|
| `backendUrl` | `http://localhost:8080` | Address of the service. Empty means the origin of the web page. |
| `oidcIssuer` | empty | Issuer for the sign-in page. Empty means no sign-in, which works only with `runLocal`. |
| `oidcClientId` | empty | Public client ID, Authorization Code with PKCE. |

Redirect URIs to register at the identity provider: the address of the web page, and `http://127.0.0.1:47823/callback`
for the desktop app.

UI tests render every screen into `SpaceTradersUI/composeApp/build/screenshots`:

```bash
cd SpaceTradersUI
./gradlew :composeApp:desktopTest
```

The credentials and the token key in `.devops` are for local use only.

## Configuration

Outside `runLocal` the service reads these environment variables and does not start without the required ones:

| Variable | Required | Meaning |
|----------|----------|---------|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | yes | PostgreSQL connection, `DB_URL` in JDBC form. |
| `OIDC_ISSUER_URI` | yes | Issuer of the access tokens, for example the Authentik provider. |
| `OIDC_AUDIENCE` | yes | Expected `aud` claim, the client ID of the app. |
| `SPACETRADERS_TOKEN_KEY` | yes | 32 random bytes in Base64 (`openssl rand -base64 32`). Encrypts agent tokens. After a change, stored agents cannot be used. |
| `SPACETRADERS_ACCOUNT_TOKEN` | no | Needed for `POST /api/register`. |
| `APP_ACCOUNTTOKENFILE` | no | File where a token entered in the UI is stored. Used by the local edition; without it the UI cannot change the token. |
| `CORS_ALLOWED_ORIGINS` | no | Comma-separated origins of the web UI. |

Every `/api/**` request needs a bearer JWT whose `groups` claim contains `spacetraders-user`.

All game requests share one limiter: 2 per second plus a burst of 30 per minute. The limit is kept in memory, so run
one instance of the service.

## Deployment

### Docker Compose

The stack runs PostgreSQL, the service and nginx with the web UI, which forwards `/api` to the service. It needs an
OIDC provider with a public client whose redirect URI is the address of the web page.

```bash
cp .devops/stack-compose/.env.example .devops/stack-compose/.env
```

Fill in the `.env` file, see [Configuration](#configuration). It holds the secrets, among them the `AccountToken`, and
git ignores it. Then build and start:

```bash
(cd SpaceTradersService && ./gradlew jibDockerBuild)
(cd SpaceTradersUI && ./gradlew :composeApp:wasmJsBrowserDistribution \
  -PbackendUrl= -PoidcIssuer=<issuer> -PoidcClientId=<client id>)
docker compose -f .devops/stack-compose/compose.yaml up -d --build
```

The application listens on <http://127.0.0.1:8080>. `WEB_ADDRESS` changes the address and port. Put a proxy with TLS in
front of it before other devices use it: browsers allow the sign-in only over HTTPS or on `localhost`.
`SERVICE_IMAGE` selects a published image instead of the local one.

The probes are `/health/live` and `/health/ready`.

### GitHub Actions

The steps for the first publication are in [docs/publishing.md](docs/publishing.md).

| Trigger | Result |
|---------|--------|
| Push to `main` | Image `ghcr.io/<owner>/spacetraders-service:main-<time>-<commit>`. |
| Push to `main`, variable `BACKEND_URL` set | Web UI on GitHub Pages. |
| Tag `v1.2.3` | Images `spacetraders-service:1.2.3`, `spacetraders-local:1.2.3` and `spacetraders-server:1.2.3`, and a GitHub Release with both Compose files and packages for Windows, macOS and Linux. |

The repository variables `BACKEND_URL`, `OIDC_ISSUER` and `OIDC_CLIENT_ID` are built into the web UI and the desktop
packages. For GitHub Pages set the source to "GitHub Actions" in the repository settings, and add the origin of the
page to `CORS_ALLOWED_ORIGINS` of the service. The packages are not signed, so Windows and macOS warn before the first
start. A new GHCR package is private: make `spacetraders-local` and `spacetraders-server` public once, or the quick start does not work for others.

## Bots

The service can play for a ship. The "Start bot" button of a ship or `/api/automation/bots` starts one bot per ship:

| Task | Behaviour | Ship |
|------|-----------|------|
| `CONTRACTS` | Accepts or negotiates a contract, buys or mines the goods, delivers them and collects the payment. | Cargo hold; a mining laser when no market sells the good. |
| `MINING` | Surveys when the ship has a surveyor, extracts, delivers to an active contract and sells the rest. | Mining laser and cargo hold. |
| `SIPHONING` | Collects gas at the nearest gas giant, delivers it to an active contract and sells the rest. | Gas siphon and cargo hold. |
| `REFINING` | Makes 10 units of metal or fuel from 100 units of ore or hydrocarbon and sells them. Extracts by itself or takes the ore from your mining ships in the same system. | Refinery and a hold for 100 units. |
| `TRADING` | Buys and sells on the most profitable known route within the system, using at most half of the credits. | Cargo hold. A ship without one records market prices. |
| `JUMP_TRADING` | Trades also with the systems behind the jump gate when the profit pays for the jump (one antimatter, about 11 000 credits). Visits a new system, charts it and records its prices only when no route at home is profitable. | Cargo hold and a finished jump gate. |

Refining rarely pays: 100 units of ore usually sell for more than 10 units of metal. All bots except `JUMP_TRADING` stay in
the system where the ship is. Bots continue after a restart of the service and share the request limit with
the UI. The screen also turns on automatic registration, which registers the same callsign after a server reset.

## Tokens

| Token | Source | Use |
|-------|--------|-----|
| `AccountToken` | Create an account on <https://my.spacetraders.io> and generate the token in its dashboard. | Only for `POST /register`, which creates an agent. |
| `AgentToken` | Returned when an agent is registered. Valid until the next server reset. | Stored encrypted by the service, which adds it to game requests. It is never returned to a client. |

The service reads the `AccountToken` from the `SPACETRADERS_ACCOUNT_TOKEN` environment variable. Without it,
`POST /api/register` returns 503 and the other endpoints work. Never commit a token.

## Build and tests

```bash
cd SpaceTradersServer
./gradlew build
```

```bash
cd SpaceTradersService
./gradlew build
```

```bash
cd SpaceTradersUI
./gradlew build
```

GitHub Actions runs both builds on every pull request and on every push to `main`, see also
[GitHub Actions](#github-actions) under deployment. A weekly job compares the vendored
API specification with the official one and fails when they differ. Dependabot proposes dependency updates.

The build also checks the code style with ktlint; `./gradlew ktlintFormat` fixes most findings.
`./gradlew koverHtmlReport` writes the test coverage to `build/reports/kover/html`. In GitHub Actions the test reports,
the coverage and the screenshots are artifacts of each run.

## Monitoring

The service writes JSON logs in the ECS format; `runLocal` writes plain text. Prometheus reads
`/actuator/prometheus`, which needs no sign-in and is not reachable through the nginx of the Compose stack:

| Metric | Meaning |
|--------|---------|
| `game_requests_seconds` | Time and number of requests to the game by `method` and `status`. Every retry counts, so `status="429"` and `status="502"` show the rejected ones. `none` means that no answer came. |
| `game_ratelimit_remaining` | Last `x-ratelimit-remaining` value reported by the game. |

## Project documents

1. [roadmap.md](roadmap.md): planned work by phase.
2. [PROJECT-STATUS.md](PROJECT-STATUS.md): completed work, decisions and next steps.
3. [docs/local-server-plan.md](docs/local-server-plan.md): plan of the self-hosted game server.
