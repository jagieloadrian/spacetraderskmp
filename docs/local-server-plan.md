# Research and plan: a local, self-hosted SpaceTraders

Written 2026-12-19. Goal: play and automate SpaceTraders against our own server, started with one
`docker compose up`, without the official API (rate limits, resets, `AccountToken`).

## What exists

- The official game is hosted only: `https://api.spacetraders.io/v2`, OpenAPI spec published (`SpaceTraders.json`,
  currently v2.3.0). No official server or emulator. The server is closed source.
- Community server found: [FxIII/forktraders](https://github.com/FxIII/forktraders), "Unofficial SpaceTraders v2.3.0
  compatible server (FastAPI + SurrealDB) and lo-fi CRT TUI client", 64 operations implemented, Docker option for
  SurrealDB or embedded, universe generation and account tokens included. README mostly Italian. Check licence,
  activity and which of the ~100 operations are missing before depending on it (verify).
- Other repos found are clients of the real API, not servers: bturney/spacetraders (Elixir), RafeSymonds/
  space_traders_monolith (Go + React). Useful for ideas, not for the server.
- Our repo: `SpaceTradersService` (Spring Boot, WebFlux, JPA, a proxy to the official API with a generated client from
  the local spec v2.0.0) and `SpaceTradersUI` (Compose Multiplatform desktop and wasm, only a splash screen). The
  roadmap in `roadmap.md` already plans updating to v2.3.0 and a bot scheduler.

## Decision to make: where does the game server come from

| Option | Effort | Pros | Cons |
|--------|--------|------|------|
| A. Run forktraders as is | Days | Immediate, unblocks UI and bots, spec-compatible | Python and SurrealDB in our stack, unknown quality and gaps, one maintainer |
| B. Write our own Kotlin server (Ktor) from the OpenAPI spec | Weeks | Our stack, our tests, full control, can share models with the client | Must design the whole simulation |
| C. A first, then B only for what forktraders lacks or gets wrong | Days, then incremental | Fast start, no lock-in because the contract is the OpenAPI spec | Two systems for a while |

Recommendation: C. The contract is the official OpenAPI spec, so the server is replaceable by design. Prove the whole
chain (service, UI, bots) against forktraders in a week, record the gaps, and write the Kotlin server only if the gaps
or the maintenance risk justify it.

## Cutting the tie to the official servers

The official dependencies are few and all in `SpaceTradersService`:

1. Base URL: the generated client takes it from configuration. Make it `SPACETRADERS_BASE_URL`, default
   `http://spacetraders-server:8000/v2` in compose, official URL only as an opt-in profile.
2. Registration: the official `POST /register` needs an `AccountToken`. The local server issues one at start (forktraders
   has an account token command); store it in a compose secret, not in git. Keep the code path that sends it, so the
   official API still works.
3. Rate limiting: the shared limiter from roadmap phase 2 stays but its limits come from config, set high or off
   locally.
4. Resets: the service reads `resetDate` and `serverResets` from `GET /`. The local server controls this, so a local
   reset is one command and does not need the service to care.
5. Spec drift check from roadmap phase 3 compares against the official spec. Keep it, local server compatibility
   is then measured by running the same contract tests against both.
6. UI: no change, it only talks to our service.

## Contract tests (the safety net)

- Take the OpenAPI spec as the single source. Generate the Kotlin client from it (done already) and write a small suite
  that registers an agent, accepts a contract, buys and flies a ship, mines, sells, fulfils.
- Run the suite against the local server in CI (compose). Run it against the official API manually when a change is
  made, since the real API has rate limits and resets.
- Any behaviour the suite needs that the local server lacks becomes an issue for forktraders or a task for option B.

## If we write the server (option B): what it needs

Scope is a simulation more than a CRUD service.

- Universe generator: seed, systems, waypoints by type and traits, factions, headquarters, distances. Deterministic
  from a seed so tests are repeatable.
- Time: arrival times, cooldowns and fuel are computed from a clock that can be sped up (`TIME_SCALE`). A scheduler
  completes arrivals lazily on read, so there is no tick loop to keep alive.
- Economy: market supply and activity, price formulas, trade goods per waypoint type, supply chain endpoint.
- Agents and ships: registration, tokens (hashed, as in the standards), contracts (negotiate, accept, deliver,
  fulfil), shipyards, mounts and modules, mining and surveys, navigation modes, jump gates, construction.
- Errors: the same codes and HTTP statuses as the spec (4xxx game errors), rate limit headers optional.
- Storage: Postgres with Flyway migrations, Exposed or JPA, one writer per agent to keep actions ordered.
- Admin: reset endpoint, time scale, seed, `GET /` with `resetDate` and `serverResets`.
- Order of work: universe and registration, contracts and the first mining loop, markets, shipyards and fleet, then
  jump gates and construction. Each step ends with the contract suite green for those operations.

## Deployment: a local game with one command

`docker-compose.yml` at the repo root:

- `spacetraders-server` (forktraders image, later ours) with its database volume and an admin token from `.env`.
- `postgres` for `SpaceTradersService`, image pinned.
- `spacetraders-service` built from `SpaceTradersService`, env `SPACETRADERS_BASE_URL`, `SPACETRADERS_ACCOUNT_TOKEN`.
- `spacetraders-ui` serving the wasm build with nginx-unprivileged.
- A `make reset` or script that wipes the server volume, regenerates the universe and prints the new account token.
- Health checks and `depends_on: condition: service_healthy`, as in the homelab runtime contract.
- Later: a Helm chart for the homelab (Flux, Vault for the tokens), same images.

## Phases

1. Week 1: compose with forktraders, point the service at it, fix the v2.3.0 items from roadmap phase 1, run the contract
   suite, list the gaps.
2. Week 2: secure `/api/auth/*` (roadmap phase 2), pin versions, README written, `make reset`.
3. Week 3: UI foundations and the first screens (register, dashboard), then roadmap phases 4 and 5 as planned.
4. Decision point: keep forktraders or start the Kotlin server, based on the gap list and licence.
5. Optional: Kotlin server in the order given above, behind the same compose service name.
6. Release: images to GHCR, wasm to Pages, desktop packages on tags (roadmap phase 7).

## Risks

- forktraders may diverge from the official behaviour (prices, cooldown rules). Fine for a local game, but bots tuned
  locally may not transfer. Say so in the README.
- The official terms of service: using the real API is fine, copying its server logic is not applicable since we do not
  have its code. A clean-room server built from the public spec and observed behaviour avoids that.
- Maintainer risk on a single-author project: pin the image by digest and keep the contract suite.
