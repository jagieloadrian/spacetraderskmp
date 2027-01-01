# Project status

## Completed (2027-01-01, third review round, branch `feature-15/standards`)

- The service, the server and the UI were reviewed again against the coding standards. Bugs got a test that failed first where a test can show them.
- Server: selling and buying back exchange goods no longer earns credits; the progress is read again after a failed save; a request body has at most 64 KB; a waypoint under a wrong system is 404.
- Service: a bot keeps running when a change cannot be saved; an answer of the game that breaks off is 502; a reset in progress is 503; no `runBlocking` is left.
- UI: the side panel opens the right ship and place, a refused token is refreshed once before signing out, Home and the market follow a reset and an arrival, expired contracts offer no actions.
- UI: Enter confirms the dialogs, the maps have zoom buttons, a screen reader tells whether animations are on. Without animations the intro is skipped.
- Compose: the game waits until its server is ready; the developer database listens only on `localhost`.
- Decision: the map reads the places again only with the refresh button, because every read costs several game requests.
- The caches of the service forget a key whose load failed. A bot starts only for a ship that the game knows, which costs one more game request.
- The images of still bodies are limited by their memory (8 million pixels) instead of their number, so a large system is not drawn again in every frame.

## Completed (2027-01-01, second review round and icon, branch `feature-15/standards`)

- All findings of the second review round are fixed, each bug with a test that failed first.
- Service: old prices are removed only after the game accepted a registration in a new reset; manual contract actions refresh the contract cache of the bots; secret files are readable only by their owner.
- UI: a lost ship or place shows an error instead of old data, the galaxy reloads after a reset, signing out during a token refresh stays signed out.
- The UI build fails below 80 % of lines or 75 % of branches too. Serializable models are not counted, because their branches are generated.
- The web page, the desktop window and the installers have an icon. The source is `favicon.svg`; `app_icon.png`, `icon.ico` and `icon.icns` are made from it by hand.
- The homelab release is removed, no deployment there is planned.
- Decision: a stored token that cannot be read is an error, not "no agent". Registering again waits for the old key or the next reset.
- Decision: background refreshes do not report errors, only the player's own actions do.
- Decision: the Gradle build cache is on, the configuration cache is off, because Jib and the Kotlin webpack task do not support it.

## Completed (2027-01-01, fixes after the review, branch `feature-15/standards`)

- The service and the server answer errors with one body: `error`, `message`, `details`. Metrics are at `/metrics`, readiness checks the database.
- Stored entities have versions (`V3__add_entity_versions.sql`), so a slow bot step cannot overwrite a newer change. Old data stays readable.
- The server keeps a reset after a restart and reports a lost database instead of losing progress. Routes, models and validation have their own files.
- Kover fails the build of the service and the server below 80 % of lines or 75 % of branches.
- The UI keeps the last data when a refresh fails, stays signed in when the identity provider is down for a moment, and a sign-in can be cancelled.
- Buttons and field borders have a contrast of at least 3:1, a selected chip has a check mark, titles shrink instead of breaking at 200 % text size.
- Decision: only a dark theme, because the game plays in space.
- Decision: `FleetService` and `ShipOperations` both call the game client. One serves the player's requests, the other plans the steps of a bot.
- Decision: a contract bot compares prices with the whole payment, including the part already paid, so it finishes accepted contracts.

## Completed (2027-01-01, coding standards, branch `feature-15/standards`)

- Every test written for this project since roadmap phase 0 has given, when and then markers. No `!!`, `Thread.sleep` or `runBlocking` is left.
- The service and the server log through kotlin-logging. Warnings are errors in the service too, except deprecations in the generated client.
- Every screen and shared component has a `@Preview` in `desktopDev`, which is not shipped with the game. The screenshot tests render the same previews. There is no light preview, because the game has only a dark theme.
- The UI gets its services and view models from Koin with the Koin Compiler Plugin 1.3.0-Beta1, because no stable version supports Kotlin 2.5.0. Move to 1.3.0 when it is out.
- All service tests have names with "should". The empty context test is gone, because every integration test starts the context.
- The squash commit of PR #2 was rewritten locally without `Co-Authored-By` lines and with a Conventional Commits title. It still needs a force push to `main`.
- Open: the job `image` on `main` fails at "Publish to GHCR". The same build and push work with a local registry, so check the access of the package.

## Completed (2026-12-31, package for players, branch `feature-14/roadmap`)

- A release has `space-traders-game.zip` with start and stop scripts for Windows, macOS and Linux and a `README.txt` in Polish and English.
- Every pull request packs the same zip and starts the game from it, also after a stop. `quickstart` does it with the published release.
- `build.sh` builds the game from the sources with one command. The README has separate parts for players and for programmers.
- Checked here on Linux: the packed game, and the server and the backend from sources without an account.
  Not checked: `start.bat` on Windows, `start.sh` on macOS and the workflows on GitHub.
- Decision: the zip has no images, so the GHCR packages must be made public once, see `docs/publishing.md`.
- The code has the MIT license. Commits of this branch use the GitHub noreply address.
- Decision: the API specification has the license "No Permission", so the build downloads it and the repository and the history of this branch do not contain it. A changed file gives a warning, not an error, because the official address has no versions.
- Decision: the font `TRQuicksilverITCNormal.ttf` stays, although it looks commercial.

## Completed (2026-12-31, living scenes, branch `feature-14/roadmap`)

- Every screen lies on a moving nebula with stars. Panels look like a ship display instead of plain cards.
- Planets, asteroids and stars are drawn by shaders and turn slowly. The look follows the climate of the place.
- The map has a camera: it flies to the chosen place, the wheel zooms, dragging moves. Opening a system flies into its star.
- Ships have 3D models by their frame: a scene on the home and ship screens, holograms in the fleet and in shipyards.
  A flying ship leaves a rainbow trail, a mining ship fires its laser until it is ready again.
- Animations can be turned off in the language menu. They start turned off when the system asks for reduced motion.
- Countdowns start again for a new flight or cooldown, they used to stay at "Arrived".
- A new message replaces the previous one at once, messages used to wait for each other.
- Measured in Chrome on an Intel HD 630 at 1440 x 900: 59 frames per second on the home screen and on the map.
- Decision: no 3D or animation library. `ShaderProgram` is the only platform code (`skikoMain`), models are lists of points in `Spacecraft.kt`.
- Decision: UI tests run without animations, because the tests draw on the processor. `EffectsTest` covers the animated mode.

## Completed (2026-12-31, publication jobs and new bots, branch `feature-14/roadmap`)

- Every pull request builds the local edition, starts it, registers an agent and runs a bot (`smoke-test.sh`).
- A release checks that `compose.yaml` from the release starts without signing in to the registry.
- `docs/publishing.md` lists the steps that need the owner of the repository.
- New bots: `SIPHONING`, `REFINING` and `JUMP_TRADING`. The choice of a task shows only what the ship can do.
- The ship screen shows the technical state and, at a shipyard, repairs or scraps the ship after a confirmation with the price.

## Completed (2026-12-31, player flow, branch `feature-14/roadmap`)

- The player flow is drawn in `docs/ux-flow.svg`; `docs/ux-flow.md` lists the review findings and the deliberate deviations.
- A "Next step" card on the home screen and in the side panel leads through a contract in five steps and does the current one in place.
  When no market sells the goods, it leads to the asteroids.
- The side panel shows the earnings since the game was opened, ships by urgency and the goods with a place that buys them.
- The Bots tab is gone: bots are started and stopped on the ship cards and on the ship screen, the registration switch is on the home screen.
- `GET /api/market/places/{systemId}` tells what every market of a system sells and buys, from data cached for 6 hours.

## Completed (2026-12-30, navigation, search and summary, branch `feature-14/roadmap`)

- Screens form a stack. The browser and mouse Back and Forward buttons move inside the game.
- The galaxy search highlights matching systems and dims the others.
- A side panel shows credits, ships, bots, the contract and the cargo of all ships. Narrow windows show a short strip.
- The map has a button that finds the player's ships one after another. A place without a ship offers to send one.
- The market can fill the tank. It warns when a bot flies the ship and refreshes ships every 10 seconds, because an old cargo limit made
  purchases fail.

## Completed (2026-12-30, understandable UI, branch `feature-14/roadmap`)

- Polish and English, chosen in the top bar or taken from the browser. `tr("English text")` looks up `ui/Polish.kt`; a test fails when a text
  or a game symbol has no translation. Bot messages and common errors of the game are translated by pattern, the rest stays English.
- The Map tab shows the system as a solar system: pointing at a place tells what it offers, clicking it sends a ship there.
  The galaxy view shows the star systems. The list of systems and the list of destinations are gone.
- Registration shows factions as cards. The own server gives every faction its own description.
- The home screen names the next step. Ships dock and leave the dock by themselves, the buttons for it are gone.
- Decision: the title font has no Polish letters, so Polish titles use words without them; a test guards this.
- To add a language: a value in `Language` with its three maps, and the plural of credits in `Format.kt`.

## Completed (2026-12-30, review of the service and the server, branch `feature-14/roadmap`)

- All 13 findings of the review are fixed, each with a test: refuelling of small ships, bots that stopped silently, early server resets, contracts without payment, unsellable goods, fuel in trade routes, cooldown answers, flight mode changes and asteroid warnings.
- Decision: the service no longer checks modules, mounts and location before an action. The game does, and each check cost calls from the rate limit.
- UI restyled after the splash screen (2026-12-30): black background, rainbow stripe, Quicksilver for titles and big numbers.
  Two columns in wide windows, meters for fuel, cargo, contracts and flights, a home screen with ships, bots and the contract,
  a system map with waypoint types and own ships, market prices as buttons. Checked in Chrome against the own server.

## Completed (2026-12-30, comparison with the official server, branch `feature-14/roadmap`)

- The own server was compared with the live API and the documentation, see `docs/official-comparison.md`. Error codes, start state, asteroid limits, ship events, prices, trade volumes and yields were corrected.
- Found on the way: the official game answers 403 for a ship that is gone, the bots waited for 404 and never stopped. Fixed.
- The measurements used the agent `AGENT_TEST`: fuel was bought and mined ore sold, no contract was accepted.

## Completed (2026-12-30, own game server, branch `feature-14/roadmap`)

- `SpaceTradersServer`: all 59 operations of the 2.3.0 specification, each answer checked against the specification in a test. 31 tests, line coverage 98 %.
- The local edition now plays on this server without an account and without a token. The official game stays available through `compose.official.yaml`.
- Checked with the real Compose stack: registration in headless Chrome, bots mining and trading with profit, a server outage and restart, a universe reset with automatic registration. A bot delivered 56 of 120 units of a contract; a completed contract was seen only in the tests.
- Decisions: game state is held in memory and written to PostgreSQL as JSON documents after each request, requests run one at a time. This suits a few players, not a public server.
- The specification requires `ship` at registration, `departure` in a route and `symbol` of a shipyard ship without defining them. The server sends them.

## Completed (2026-12-30, branch `feature-14/roadmap`)

- All roadmap branches are joined in `feature-14/roadmap`.
- Local edition: one `compose.yaml` and Docker are enough to play. The page asks for the account token; there is no sign-in and no variable to set.
- Checked from an empty folder in headless Chrome with a fake game: token, registration, bot, wrong token, restart with kept data. The server status came from the live game API. Not checked with a real account token.

## Completed (2026-12-29, branch `feature-13/quality`)

- Roadmap phase 8 finished: ktlint in both builds, Kover coverage and report artifacts in CI, metrics of the game API for Prometheus, JSON logs.
- Coverage of lines: service 92 %, UI 90 % (desktop target).
- UI tests of the key screens exist since phases 4 to 6: 52 tests, among them every screen in a narrow and a wide window and with doubled text.
- The status endpoint printed the whole game response to the standard output, which broke the JSON logs. Removed.

## Completed (2026-12-29, branch `feature-12/deployment`)

- Roadmap phase 7 finished: service image built with Jib for amd64 and arm64, Compose stack with nginx, publishing to GHCR, GitHub Pages and desktop packages on tags.
- The Compose stack was started with a fake game and a small test identity provider: sign-in with PKCE, registration and the bots screen worked in headless Chrome with the production web build.
- The `.deb` package was built and its content checked. It was not installed or started. The Windows and macOS packages, GHCR and Pages can be checked only by the workflows on GitHub.

## Completed (2026-12-29, branch `feature-11/automation`)

- Roadmap phase 6 finished: bots for mining, contracts and trading, stored market prices, automatic registration after a server reset, a screen to control them.
- Three bots played against a fake game server: contracts were fulfilled, ore was delivered and sold, the service was restarted and the server was reset. Not checked with a real agent.

## Completed (2026-12-29, branch `feature-10/game-screens`)

- Roadmap phase 5 finished: agent registration, home, contracts, fleet, ship (navigation, cargo, extraction, equipment), systems with a map, waypoints (shipyard, market, jump gate, construction).
- Three defects found while running the UI against the service: markets and shipyards were requested without the agent token, so the game hid the prices; the service sent `null` fields to the game; waypoints could not be listed by trait alone.
- The flows were checked in headless Chrome with the real service and a fake game server, because no `AccountToken` was available.

## Completed (2026-12-29, branch `feature-9/ui-foundations`)

- Roadmap phase 4 finished: Ktor client for the service, navigation, sign-in with OIDC (Authorization Code with PKCE, browser redirect on the web and a loopback address on desktop), Material 3 theme, countdown to the next reset.
- The web build was checked in headless Chrome against `runLocal` and the live game API. The desktop window was not started, its screens are rendered in tests.

## Completed (2026-12-29, branch `feature-8/dependency-updates`)

- Roadmap phase 3 finished: Spring Boot 4.2.1, Kotlin 2.4.21 (service) and 2.5.0 (UI), Compose Multiplatform 1.13.0, Gradle 9.9.4, JDK 21, Dependabot, weekly spec comparison.
- Integration tests share one Spring context, database and MockServer.

## Completed (2026-12-29, branch `feature-7/backend-security`)

- Roadmap phase 2 finished. Every `/api/**` endpoint needs an OIDC access token with the group `spacetraders-user`; `/api/auth/*` is removed.
- The service finds the agent by the `sub` of the user, one agent per user and server reset. The `token` header is gone and `POST /api/register` no longer returns the game token.
- Agent tokens are encrypted with AES-GCM. The schema is managed by Flyway.
- Game requests share one rate limiter, retry 429 (all methods) and 502 (GET only) and have timeouts.
- `./gradlew runLocal` starts the service with a fixed local user.
- Checked with `runLocal` against the live API and with signed test JWTs. Not checked with a real Authentik.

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

- In the browser the in-game Back uses the browser history, so both histories stay equal. A page reload starts again at the login screen.
- The side panel reloads every 15 seconds, after every action and when a ship arrives.
- `nextStep` is a pure function of ships, bots, contract and markets. It looks for sellers only in the system of the ship.

- The sign-in without a password lives in the source set `local` and only in the image `spacetraders-local`. The server image does not contain it.
- The local edition answers only requests addressed to `localhost` and refuses changes sent by other websites.
- The database password of the local edition is fixed, because the database has no published port.
- `/metrics` needs no sign-in. It holds no tokens or names, and nginx of the Compose stack does not forward it.
- The Spring BOM is a Gradle platform instead of the `io.spring.dependency-management` plugin, which replaced the Kotlin compiler version inside ktlint.
- Jib instead of `bootBuildImage` or a Dockerfile, as the coding standards require.
- GitHub needs no `AccountToken`: nothing is deployed from there. The token lives in the `.env` file next to the Compose stack.
- GitHub Pages is published only when the variable `BACKEND_URL` is set, because the page is useless without a service.
- The web image is not published, because the OIDC settings are built into it.
- A bot step looks at the ship and does the next action, so bots keep no progress of their own and continue after a restart.
- Bots never buy ships, modules or mounts. Only `JUMP_TRADING` leaves the system.
- `JUMP_TRADING` uses only prices of markets the atlas knows. A price of an uncharted place made it jump back and forth.
- `JUMP_TRADING` goes scouting only when no known route is profitable, because every jump costs one antimatter.
- `REFINING` takes ore from own mining ships, because a refining freighter has no laser. 10 units of metal usually earn less than 100 units of ore.
- A trading bot spends at most half of the credits on one purchase.
- Goods are dropped only when they were extracted and no market in the system buys them.
- An optional `@AgentToken` is `null` when the user has no agent, a required one answers 404.
- Screens reload the ship after every action instead of merging partial responses.
- No `shared` module: the UI declares only the fields it shows, the service uses generated models.
- Access tokens stay in memory. After a page reload the user signs in again through the session of the identity provider.
- The UI has only a dark theme, because the retro look is built on black. Colours mark states and types, not decoration.
- The system map uses a square-root scale, otherwise the inner planets cover each other.
- The service uses the Kotlin version managed by Spring Boot; the UI uses the latest one.
- The generator has no Jackson 3 support for WebClient, so its own `Serializer` stays on Jackson 2 and is not used. The service reads game responses with Jackson 3.
- Enum constants keep the full API name (`MODULE_WARP_DRIVE_I`); the generator no longer strips the prefix.

- OIDC resource server instead of own accounts and passwords, as the coding standards require. E-mail addresses are no longer stored.
- 502 is not retried for actions, because a purchase could run twice.
- A 401 from the game becomes 502, so the UI does not take it for an expired sign-in.
- The old table `space_trader_user` is left in existing databases. It has no owner column and holds plain text tokens of past resets; drop it by hand when it is not needed.
- `feature-7/backend-security` is based on `feature-6/api-2-3-0`.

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

- Version 2.4.0 is announced on the staging site. Compare again when the official server runs it.
- Publish: follow `docs/publishing.md` (push, pull request, variables, tag, public packages). Nothing has been pushed yet.
- Register an agent with a real `AccountToken` once. The spec defines `ships` in the response but lists `ship` as required, so the real field name is unconfirmed.
- Create the Authentik provider in the infra repository: group `spacetraders-user`, `groups` in the access token.
- First workflow run on GitHub has not been observed yet — check Actions tab after push.
