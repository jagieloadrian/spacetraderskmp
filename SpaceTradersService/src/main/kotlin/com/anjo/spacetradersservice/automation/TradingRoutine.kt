package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.model.MarketPrice
import com.anjo.spacetradersservice.service.MarketPriceService
import org.springframework.stereotype.Component
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

private val PRICE_LIFETIME = 15.minutes
private val SCOUT_WAIT = 5.minutes
private val IDLE_WAIT = 1.hours

@Component
class TradingRoutine(
    private val operations: ShipOperations,
    private val atlas: SystemAtlas,
    private val prices: MarketPriceService,
    private val seller: CargoSeller,
) : BotRoutine {
    override val task = BotTask.TRADING

    override suspend fun step(
        ship: Ship,
        token: String,
    ): BotStep {
        seller.unload(ship, token)?.let { return it }
        val map = atlas.map(ship.nav.systemSymbol)
        if (map.posts.isEmpty()) return BotStep("This system has no market", IDLE_WAIT)

        val known = prices.inSystem(ship.nav.systemSymbol)
        val here = ship.nav.waypointSymbol
        val budget = (operations.agent(token).credits / 2).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val route =
            bestRoute(known, map, here, ship.freeSpace, budget)
                ?: return visitOldest(ship, map, known, PRICE_LIFETIME, token)
                    ?: BotStep("No profitable route, prices are current", SCOUT_WAIT)
        return load(ship, route, token) { bestRoute(prices.inSystem(ship.nav.systemSymbol), map, here, ship.freeSpace, budget) }
    }

    suspend fun load(
        ship: Ship,
        route: TradeRoute,
        token: String,
        currentRoute: suspend () -> TradeRoute?,
    ): BotStep {
        val here = ship.nav.waypointSymbol
        if (route.from != here) return operations.travel(ship, route.from, token)
        operations.dock(ship, token)
        operations.market(here, token)
        val fresh = currentRoute()
        if (fresh == null || fresh.from != here) return BotStep("The price at $here changed, looking for another route")
        val cost = operations.buy(ship, fresh.good, fresh.units, token)
        return BotStep("Bought ${fresh.units} ${fresh.good} for $cost credits to sell at ${fresh.to}")
    }

    suspend fun visitOldest(
        ship: Ship,
        map: SystemMap,
        known: List<MarketPrice>,
        lifetime: Duration,
        token: String,
    ): BotStep? {
        val seen = known.groupBy { it.waypointSymbol }.mapValues { (_, offers) -> offers.maxOf { it.observedAt } }
        val here = ship.nav.waypointSymbol
        val target =
            map.posts
                .map { it.waypoint.symbol }
                .minWithOrNull(compareBy({ seen[it] ?: Instant.EPOCH }, { map.distance(here, it) }))
        val fresh = Instant.now().minus(lifetime.toJavaDuration())
        if (target == null || seen[target]?.isAfter(fresh) == true) return null
        if (target != here) return operations.travel(ship, target, token)
        operations.dock(ship, token)
        operations.market(here, token)
        return BotStep("Recorded prices at $here")
    }
}
