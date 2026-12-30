# Player flow and UI review

![Player flow](ux-flow.svg)

## Findings

Reviewed on 2026-12-30 against `general/05-ui-ux`, `kotlin/06-compose-multiplatform`, the M3 audit of `android-ux` and `material-3`,
the `compose` references and `frontend-design`.

| Finding | Rule | Change |
|---------|------|--------|
| Screens followed the API, so the player had to know the order of actions | Navigation answers "what is here, what next" | "Next step" card does the current step in place |
| The contract did not say where its goods are sold | No dead ends | The service lists what every market sells and buys |
| Many first contracts ask for ore that no market sells | No dead ends | The card explains it and opens the asteroids or starts a bot |
| The side panel showed totals without a use | Every element helps to act | Next step, ships by urgency, goods with their buyer |
| Bots had a separate tab | Related things together | Bots are started and stopped on ships, 4 tabs instead of 5 |
| Several yellow buttons in one panel | One emphasized action | Only the first choice is filled |
| Clickable rows looked like text | Links look like links | Rows that open something have an arrow |
| Section titles were 22 sp | Title M, 16 / 24 | `titleMedium` with weight 600 |
| Wrapped buttons touched each other | 8 dp between targets | Vertical spacing in `ActionRow` |
| A full hold disabled buying without a reason | Explain a disabled state | A note above the prices |
| Equipment pushed the main actions down | Most important content first | Equipment is folded |
| `collectAsState` ignored the lifecycle | Compose state collection | `collectAsStateWithLifecycle` |

## Deliberate deviations

- Pure black background and hand-picked colours: the retro look is built on them. Contrast stays above 4.5:1.
- Only a dark theme, and no `@Preview`: `ScreenshotTest` renders every screen, also at 200 % text size.
- No Koin: one object graph is created in `createServices()`.
- Loading shows a progress bar instead of a skeleton.
