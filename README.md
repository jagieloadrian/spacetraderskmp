# SpaceTradersKMP

A space trading game that you play in the browser: fly ships between planets, mine asteroids, trade, fulfil contracts and
let bots earn while you are away. It is a client, a backend and an own game server for the API of
[SpaceTraders](https://spacetraders.io), written in Kotlin. The game speaks English and Polish.

1. [I want to play](#i-want-to-play): no programming, about five minutes.
2. [I am a programmer](#i-am-a-programmer): build it from the sources and change it.

## I want to play

You need a computer with Windows, macOS or Linux and [Docker Desktop](https://docs.docker.com/get-started/get-docker/), a free
program that runs the game. On Linux Docker Engine with the Compose plugin is enough.

1. Install Docker Desktop, start it and wait until it is ready.
2. Download [space-traders-game.zip](https://github.com/jagieloadrian/spacetraderskmp/releases/latest/download/space-traders-game.zip)
   and extract the whole file to any folder.
3. Start the game:
   - Windows: double-click `start.bat`. When Windows warns about the file, choose "More info" and "Run anyway".
   - macOS and Linux: open a terminal in the folder and run `sh start.sh`.
4. The game opens at <http://localhost:8080>. Press "Start", choose a callsign and follow the "Next step" card.

The first start downloads several hundred megabytes. After that the game needs no internet connection, and never an account.

| I want to | Do this |
|-----------|---------|
| Stop the game | `stop.bat` or `sh stop.sh`. Ships and credits are kept. |
| Play again | `start.bat` or `sh start.sh`. |
| Install a new version | Download the new zip and start it. The progress is kept. |
| Change the language or turn the animations off | The menu in the top right corner. |
| Delete the game with the progress | `docker compose down -v` in the folder. |

| Problem | Solution |
|---------|----------|
| "Docker does not answer" | Start Docker Desktop and wait until it is ready. On Linux your user must be allowed to run `docker`. |
| "The game did not start" | Another program may use port 8080. Windows: `set PORT=8090` and `start.bat` in the same command window. macOS and Linux: `PORT=8090 sh start.sh`. |
| The page looks old after an update | Reload it with Ctrl+F5, on macOS with Cmd+Shift+R. |

The release also has packages for Windows (`.msi`), macOS with Apple silicon (`.dmg`) and Debian or Ubuntu (`.deb`). They show
the game in its own window instead of the browser, and the game from the zip must be running on port 8080. They are not signed, so the
system warns before the first start.

### Settings

These variables can be set before the start, in the same way as `PORT`:

| Variable | Default | Meaning |
|----------|---------|---------|
| `PORT` | `8080` | Port of the page. |
| `TIME_SCALE` | `10` | How many times faster than the official game flights, cooldowns and markets run. |
| `SEED` | `1` | Number from which the universe is built. It is read when a new game starts. |
| `ADMIN_TOKEN` | empty | Turns on the [admin commands](#own-game-server). |

This edition has no sign-in, so it answers only requests from the same computer. Do not publish its port to a network;
for that use the [server stack](#docker-compose).

### The official server

To play at spacetraders.io the same way, download `compose.official.yaml` from the release and run
`docker compose -f compose.official.yaml up -d`. The page then first asks for the [account token](#tokens). Both editions
use port 8080 by default and keep separate data.

## I am a programmer

You need:

1. JDK 21. Gradle comes with the wrapper in each module.
2. Docker with Compose. The local database and the backend tests (Testcontainers) need it.
3. On Windows, Git Bash for the commands below.
4. An internet connection for the first build. Besides the libraries it downloads the
   [API specification of SpaceTraders](https://spacetraders.io/SpaceTraders.json) to `docs/reference`. The specification belongs to
   SpaceTraders and has no license that allows copying, so this repository does not contain it. Later builds use the downloaded file;
   delete it to get the current one. Without access to the page, save the file yourself as
   `docs/reference/SpaceTraders-2.3.0.json`.

### Build and play

```bash
git clone https://github.com/jagieloadrian/spacetraderskmp.git
cd spacetraderskmp
.devops/local-compose/build.sh
.devops/local-compose/start.sh
```

`build.sh` builds the web page and both images, `start.sh` is the same script that players get. After a change run both again;
`.devops/local-compose/stop.sh` stops the game.

### Change the code

Here each part runs from the sources, without images and without an account. Stop the game first, because it also uses port 8080.
Start every block in its own terminal, in the repository root.

1. Database, on port 5432:

   ```bash
   docker compose -f .devops/postgres/docker-compose.yml up -d postgres
   ```

2. Game server, on port 8090:

   ```bash
   cd SpaceTradersServer
   PORT=8090 DB_URL=jdbc:postgresql://localhost:5432/space_trader_db DB_USERNAME=space_trader_admin \
     DB_PASSWORD=password ST_ACCOUNT_TOKEN=local-account ST_TIME_SCALE=10 ./gradlew run
   ```

3. Backend, on <http://localhost:8080>, with Swagger UI on <http://localhost:8080/swagger-ui.html>:

   ```bash
   cd SpaceTradersService
   APP_BASEURL=http://localhost:8090/v2 APP_REQUESTSPERSECOND=20 SPACETRADERS_ACCOUNT_TOKEN=local-account ./gradlew runLocal
   ```

4. Web UI. The dev server prints its address, usually <http://localhost:8081>:

   ```bash
   cd SpaceTradersUI
   ./gradlew :composeApp:wasmJsBrowserDevelopmentRun
   ```

   Or the desktop UI: `./gradlew :composeApp:run`.

To work against the official server, skip step 2 and start the backend with only
`SPACETRADERS_ACCOUNT_TOKEN=<account token>`, see [Tokens](#tokens).

`runLocal` signs in the fixed user from `.devops/application-local.yaml`, so requests need no token. The code behind it
lives in the source set `local` and is not part of the application jar. Never expose this mode to a network. The credentials and
the token key in `.devops` are for local use only.

### Build and tests

Each module is built on its own:

```bash
(cd SpaceTradersServer && ./gradlew build)
(cd SpaceTradersService && ./gradlew build)
(cd SpaceTradersUI && ./gradlew build)
```

The build also checks the code style with ktlint; `./gradlew ktlintFormat` fixes most findings.
`./gradlew koverHtmlReport` writes the test coverage to `build/reports/kover/html`. UI tests render every screen into
`SpaceTradersUI/composeApp/build/screenshots`.

GitHub Actions builds all modules on every pull request and on every push to `main`, and also starts the packed game. The test
reports, the coverage and the screenshots are artifacts of each run. A weekly job fails when the
official API specification differs from the one this version was tested with. Dependabot proposes dependency updates.

### UI settings

The UI takes its settings at build time, from `SpaceTradersUI/gradle.properties` or `-P` options:

| Property | Default | Meaning |
|----------|---------|---------|
| `backendUrl` | `http://localhost:8080` | Address of the service. Empty means the origin of the web page. |
| `oidcIssuer` | empty | Issuer for the sign-in page. Empty means no sign-in, which works only with `runLocal` and the local edition. |
| `oidcClientId` | empty | Public client ID, Authorization Code with PKCE. |

Redirect URIs to register at the identity provider: the address of the web page, and `http://127.0.0.1:47823/callback`
for the desktop app.

## Architecture

| Path | Content |
|------|---------|
| `SpaceTradersService` | Spring Boot 4 backend (WebFlux, coroutines, JPA). Exposes `/api/**` and forwards calls to the game API. |
| `SpaceTradersServer` | Own game server (Ktor, Exposed) with the API of SpaceTraders 2.3.0. |
| `SpaceTradersUI` | Compose Multiplatform app for desktop (JVM) and web (wasmJs). |
| `.devops/postgres` | Docker Compose file with PostgreSQL and pgAdmin. |
| `.devops/local-compose` | The game for one computer: Compose files, start scripts, build and packing. |
| `.devops/stack-compose` | Docker Compose file for a server, with sign-in. |
| `docs` | Plan of the own game server, comparison with the official one and the publishing guide. |
| `gradle` | Download of the official API specification, shared by the three builds. |

The service calls `https://api.spacetraders.io/v2` through a client that `openapi-generator` builds during compilation
from the unmodified official specification, which the task `downloadSpec` fetches. The Gradle task `adaptSpec` first
adds the `Authorization` header parameter and names the responses after
`SpaceTradersService/specification/response-names.properties`. A new operation needs a line in that file. PostgreSQL
stores the registered agents and their tokens. The UI talks only to this service: registration,
contracts, fleet, extraction, markets, shipyards and maps of the systems and the galaxy.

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
| `ST_SYSTEMS` | `50` | Number of systems, from 10 to 5000. |
| `ST_TIME_SCALE` | `1` | Speed of flights, cooldowns and markets. Contract deadlines and the reset use real time. |
| `ST_RESET_DAYS` | `7` | Days between resets. The local edition uses 365. |

Admin commands, here for the local edition started with `ADMIN_TOKEN=secret`:

```bash
docker compose exec server curl -X POST -H "Authorization: Bearer secret" "http://localhost:8080/admin/reset?seed=5"
docker compose exec server curl -X POST -H "Authorization: Bearer secret" -d '{"credits": 100000}' \
  http://localhost:8080/admin/agents/CALLSIGN/credits
```

A reset removes all agents. Without `seed` it takes a random one.

## Configuration

Outside `runLocal` the service reads these environment variables and does not start without the required ones:

| Variable | Required | Meaning |
|----------|----------|---------|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | yes | PostgreSQL connection, `DB_URL` in JDBC form. |
| `OIDC_ISSUER_URI` | yes | Issuer of the access tokens, for example the Authentik provider. |
| `OIDC_AUDIENCE` | yes | Expected `aud` claim, the client ID of the app. |
| `SPACETRADERS_TOKEN_KEY` | yes | 32 random bytes in Base64 (`openssl rand -base64 32`). Encrypts agent tokens. After a change, stored agents cannot be used until the old key is back. |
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
| Tag `v1.2.3` | Images `spacetraders-service:1.2.3`, `spacetraders-local:1.2.3` and `spacetraders-server:1.2.3`, and a GitHub Release with `space-traders-game.zip`, both Compose files and packages for Windows, macOS and Linux. |

The repository variables `BACKEND_URL`, `OIDC_ISSUER` and `OIDC_CLIENT_ID` are built into the web UI and the desktop
packages. For GitHub Pages set the source to "GitHub Actions" in the repository settings, and add the origin of the
page to `CORS_ALLOWED_ORIGINS` of the service. The packages are not signed, so Windows and macOS warn before the first
start. A new GHCR package is private: make `spacetraders-local` and `spacetraders-server` public once, or the game does not start for others.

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

## Monitoring

The service writes JSON logs in the ECS format; `runLocal` writes plain text. Prometheus reads
`/metrics`, which needs no sign-in and is not reachable through the nginx of the Compose stack:

| Metric | Meaning |
|--------|---------|
| `game_requests_seconds` | Time and number of requests to the game by `method` and `status`. Every retry counts, so `status="429"` and `status="502"` show the rejected ones. `none` means that no answer came. |
| `game_ratelimit_remaining` | Last `x-ratelimit-remaining` value reported by the game. |

## Project documents

1. [roadmap.md](roadmap.md): planned work by phase.
2. [PROJECT-STATUS.md](PROJECT-STATUS.md): completed work, decisions and next steps.
3. [docs/local-server-plan.md](docs/local-server-plan.md): plan of the self-hosted game server.

## License

The code is available under the [MIT license](LICENSE). It does not cover the work of others in this repository: the font
`TRQuicksilverITCNormal.ttf` and the picture `spaceship.svg` from [SVG Repo](https://www.svgrepo.com). The API specification of
SpaceTraders is downloaded during the build and is not part of the repository.
