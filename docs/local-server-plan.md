# Research and plan: our own SpaceTraders server, and one command to run everything

**Status 2026-12-30: built as `SpaceTradersServer`, see the README.** Differences from this plan: no shared module, no H2
(the service needs PostgreSQL anyway), models written by hand and checked against the specification in tests, the state
kept as JSON documents in one table, no calibration tool yet, no simulated rate limit, no admin list of agents
(`GET /v2/agents` gives it) and no change of the time scale at run time.

Written 2026-12-19, second pass the same day (supersedes the first draft). Goal: play and automate SpaceTraders against
a server we own, in Kotlin, started with one command, with no dependency on the official API.

## 1. Findings

### The contract
- Official spec checked by download on 2026-12-19: OpenAPI 3.0.1, **version 2.3.0, 55 paths, 59 operations, 74 schemas**.
  The build downloads it to `docs/reference/SpaceTraders-2.3.0.json`. Operations by tag: Fleet 37, Systems 9, Contracts 5, Agents 3,
  Global 2, Factions 2, Data 1. Server `https://api.spacetraders.io/v2`.
- The spec documents success responses only: no error schema and no numeric error codes. Rate limits, travel and fuel
  formulas, cooldown seconds, price formulas, reset frequency and universe generation are not in the spec. The docs site
  pages for game concepts could not be read automatically (they render client side), so these values must be
  measured against the real API (see section 4) or read by a person from <https://docs.spacetraders.io>.
- What the spec does state, and the server must honour: flight modes DRIFT, STEALTH, CRUISE, BURN (default CRUISE);
  one active or offered contract per agent; contract types PROCUREMENT, TRANSPORT, SHUTTLE; supply levels SCARCE to
  ABUNDANT and activity WEAK, GROWING, STRONG, RESTRICTED; `tradeVolume` limits units per trade; each fuel unit
  bought restores 100 fuel; a jump consumes one ANTIMATTER bought from the market; refining turns 100 raw units into 10
  processed; surveys carry a signature and a size (SMALL, MODERATE, LARGE) and extract-with-survey fails if the survey
  was altered; registration takes `symbol` (3 to 14 characters, uppercased), `faction` (19 symbols), optional `email`,
  and gives 175,000 credits, a command ship and a probe; pagination `page` from 1, `limit` 1 to 20 (default 10);
  `GET /` returns `serverResets.next`, `serverResets.frequency` and `resetDate`; tokens are scoped to one reset.
- Community knowledge, not confirmed here (verify by calibration): travel time of the form
  `round(distance * modeMultiplier / engineSpeed + 15)` with multipliers roughly CRUISE 25, DRIFT 250, BURN 12.5,
  STEALTH 30, and fuel roughly distance for CRUISE, 1 for DRIFT, twice the distance for BURN. Treat these as defaults in
  configuration, never as constants in code.

### Existing servers
- [FxIII/forktraders](https://github.com/FxIII/forktraders): Python 3.14, FastAPI, SurrealDB, Socket.IO, TUI client.
  Read on 2026-12-19: **5 commits, all from 13 to 15 December 2026, 0 stars, 0 forks, no releases, no licence file
  (so no right to reuse it), no Dockerfile.** It claims v2.3.0 and 64 operations, but the official 2.3.0 file has 59, so
  it follows a different revision or counts extras. Its design notes are worth reading as a reference: lazy
  reconciliation of state on read and write (no background workers), cooldown stored as `totalSeconds` plus
  `expiration`, optimistic concurrency, `reset_id`, `token_version` for revocation, CLI commands `reset-universe`,
  `create-account`, `issue-account-token`, `revoke-agent-token`.
- No other server exists. bturney/spacetraders mentions a private simulator whose source is not public. The official
  docs list a hosted mock server at stoplight.io, which only returns example responses and needs the network.
- Conclusion: do not depend on forktraders (days old, unlicensed, one author, Python 3.14). Write our own, using its
  design notes as ideas only, from the public spec and measured behaviour.

## 2. Decision

Build `SpaceTradersServer`, a Kotlin server in this repository, spec first.

- Stack: Ktor 3 server, kotlinx.serialization, Exposed, Flyway, Postgres for deployment and H2 or SQLite file mode for
  a zero-dependency local run (the standards allow Exposed with Flyway). Models are generated from the spec with the
  openapi-generator already used for the client (models only, routes by hand, so game logic stays readable).
- Shared module `spacetraders-api` (KMP) holding the generated models so the service, the server and later the UI use
  the same types.
- No real-time loop. As in forktraders' design, state is reconciled lazily: a ship in transit arrives when read after its
  `arrival`; cooldowns expire by timestamp; markets drift when read. This makes the server restartable, testable with a
  fake clock, and cheap.
- A configurable clock speed `ST_TIME_SCALE` (1 = real, 60 = a minute per second) so a local game is playable in an
  evening. Rate limiting off by default locally, on by config with the official numbers once confirmed.

## 3. Server design

Packages by feature (standards): `universe`, `agents`, `fleet`, `navigation`, `mining`, `markets`, `shipyards`, `contracts`,
`jumpgates`, `construction`, `admin`, plus `common` (error body, clock, config, auth).

- Auth: two bearer token kinds as in the spec. AccountToken issued by an admin command; AgentToken issued by `POST /register`,
  stored hashed, bound to `reset_id`, revocable. 401 for missing or stale tokens, 403 where the spec implies it.
- Errors: one error mapper with the official shape `{ "error": { "message", "code", "data" } }`, codes copied from the
  real API as they are observed (section 4). Unknown code is a bug, not a guess.
- Universe: deterministic from `ST_SEED`: systems on a plane, waypoint types and traits, jump-gate graph, factions with
  headquarters, markets and shipyards by waypoint trait, starting system per faction. Seeded RNG injected, never global.
- Reset: `POST /admin/reset` (admin token) creates a new `reset_id`, `reset_date`, regenerates the universe, invalidates all
  AgentTokens. `GET /` serves `serverResets` from the schedule in config.
- Concurrency: one optimistic version per agent aggregate; actions of one agent are serialised, different agents run in
  parallel.
- Admin API (not in the official spec): reset, time scale, grant credits, list agents, export and import a universe seed,
  health and ready routes (`/health/live`, `/health/ready`) as in the runtime contract.
- Order of work, each step ends with the contract suite green for its operations:
  1. `GET /`, `POST /register`, agents, factions, systems and waypoints (read side), universe generator, reset.
  2. Fleet read, orbit, dock, navigate, flight mode, refuel, cargo; lazy arrival.
  3. Contracts: negotiate, accept, deliver, fulfil.
  4. Markets: tradeGoods, buy and sell, supply and price drift, transactions.
  5. Mining: survey, extract, extract with survey, siphon, jettison, refine, cooldowns.
  6. Shipyards, mounts and modules, scan, chart.
  7. Jump gates, jump, warp, construction supply, supply chain, scrap and repair (preview features last).

## 4. Calibration against the real API (so we are not guessing)

A small CLI `calibrate` in the repo, run by hand with a real AccountToken, never in CI:
- registers an agent, then records raw responses for a fixed script of actions (navigate in each mode over several
  distances, extract, survey, refuel, buy and sell with several volumes, contract negotiation) into
  `calibration/*.json`, together with timestamps and rate-limit headers;
- a Kotlin test fits the travel and fuel formulas, cooldown seconds, price steps and error codes from those files and
  fails when the server's configuration disagrees by more than a tolerance;
- the recording respects 2 requests per second and a burst of 30 per minute (to be confirmed from the headers it
  records), so one run takes minutes, not seconds.
This gives a repeatable, honest compatibility measure and keeps the numbers out of code.

## 5. Everything with one command

Target experience on a clean machine with Docker: `cp .env.example .env && docker compose up`.

Components and compose services:

| Service | Image | Notes |
|---------|-------|-------|
| `postgres` | `postgres:17`, pinned | volume, healthcheck `pg_isready` |
| `spacetraders-server` | built from `SpaceTradersServer` (Gradle `jibDockerBuild` or a COPY-only Dockerfile) | env `ST_SEED`, `ST_TIME_SCALE`, `ST_ADMIN_TOKEN`; on first start it generates the universe |
| `spacetraders-service` | built from `SpaceTradersService` | env `SPACETRADERS_BASE_URL=http://spacetraders-server:8080/v2`, account token from the server |
| `spacetraders-ui` | nginx-unprivileged serving the wasm build, `/api` proxied to the service | one origin, no CORS |
| `pgadmin` | optional, behind a `tools` profile | as today |

- Start order by `depends_on: condition: service_healthy`. A one-shot `bootstrap` service waits for the server, creates the
  account token and writes it to a shared volume the service reads, so no copy and paste is needed.
- Files to add: `docker-compose.yml`, `.env.example`, `Makefile` with `up`, `down`, `reset` (wipes the server volume and
  regenerates the universe with a new seed), `logs`, `test`, and `docs/running-locally.md`.
- Without Docker: `./gradlew runLocal` starts the server with H2 on port 8080 and the service on 8081 (a composite
  Gradle task), and `./gradlew :SpaceTradersUI:composeApp:wasmJsBrowserDevelopmentRun` or the desktop app for the UI.
  The roadmap's existing `runLocal` idea fits here.
- Homelab later: the same images, a Helm chart, Flux, secrets in Vault, as in the homelab runtime contract.
- CI: build all modules, run the contract suite against the server container, push images to GHCR on tags, as in
  roadmap phase 7.

## 6. Contract tests

- Spec-driven: a test walks the spec and checks every operation of the server returns a body valid against its response
  schema (JSON schema validation of the generated schemas). This catches drift cheaply.
- Scenario tests per feature step (section 3) with a fake clock: register, buy a miner, mine, sell, fulfil a contract.
- The same scenario suite is parametrised by base URL, so it can be pointed at the official API by hand.

## 7. Phases and estimate

1. Foundations (1 week): modules, shared models, Ktor skeleton with auth, error mapper, health, config, Flyway, compose.
2. Universe and read side (1 week).
3. Fleet, navigation, contracts (2 weeks).
4. Markets and mining (2 weeks).
5. Shipyards, mounts, scans, jump gates, construction (2 weeks).
6. Calibration run and tuning, README and `running-locally.md` (1 week).
7. Then the existing roadmap items for service and UI continue unchanged (phases 1, 2 and 4 to 6 of `roadmap.md`).
Roughly two months of part-time work for full coverage. A playable slice (phases 1 to 4) is about six weeks.

## 8. Risks

- Fidelity: the real game's economy is not public, so prices and yields will differ. Fine for a local game; say so in
  the README. Bots tuned locally need recalibration for the real API.
- The spec changes between resets. Keep the weekly spec diff job from roadmap phase 3 and the checksum
  of the tested spec in `gradle/specification.gradle.kts`.
- Scope: 59 operations with real simulation. Cut preview features (scrap, repair) and construction if time runs out.
- Legal: building from the public spec and observed behaviour is fine. Do not copy the official docs text or assets.
