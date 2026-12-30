# Own server compared with the official one

Measured on 2026-12-30 against `https://api.spacetraders.io/v2` (version 2.3.0) with a new agent, and compared with the
[documentation](https://spacetraders.io/quickstart/new-game), the
[changelog](https://staging.spacetraders.io/resources/changelog) and the
[specification repository](https://github.com/SpaceTradersAPI/api-docs), whose operations are the same as in our copy.

## The same

| Area | How it was checked |
|------|--------------------|
| Operations | All 59 of the specification. A test checks the shape of each answer. |
| Error status and code | 83 requests sent to both servers. One differs: the body for a route that does not exist. |
| Flight time and fuel | 18 flights in CRUISE, BURN, DRIFT and STEALTH, equal to the second. |
| Cooldowns | Survey 90 s, extraction, siphoning and scan 80 s for the command ship. |
| Start | 175,000 credits, docked command ship, probe at the shipyard that sells mining drones, contract for an ore. |
| Prices | Goods and ships that were seen. Tests hold ten goods and six ships within 3 % of the measurement. |

## Estimated

Not visible to a new agent, so the numbers are guesses: prices of goods and ships not sold in the starting system, how
fast markets recover, the chance and size of ship damage, exact asteroid limits (the changelog says about 10 and 20
extractions a minute), contract rewards (one sample), repair prices, scrap prices (one sample) and jump cooldowns.
Extraction yields come from six samples.

## Different on purpose

- 50 systems instead of about 7,000, and 5 factions instead of 19. Agents start in the home system of the faction.
- Fewer goods: the supply chain has no rare goods such as `QUANTUM_DRIVES`.
- No rate limit.
- Markets do not grow with trade, and ship prices do not move.
- `/my/account`, `/my/factions` and `/error-codes` are missing. They work officially but are not in the specification.
- A route has `departure`, a registration has `ship` and a shipyard ship has `symbol`. The specification requires them; the
  official server does not send the first and the last. The registration answer was not compared.

## Version 2.4.0

The staging changelog announces combat, salvage, reputation, waypoint storage, finite asteroids and new rules for jumps
and outfitting. The official server still runs 2.3.0. The weekly `spec-drift` workflow reports when the specification
changes.
