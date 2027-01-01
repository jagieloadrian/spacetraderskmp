package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.model.MarketPrice
import com.anjo.spacetradersservice.service.MarketPriceService
import com.anjo.spacetradersservice.utils.systemOf
import org.springframework.stereotype.Component
import java.time.Instant
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

private const val ANTIMATTER = "ANTIMATTER"
private const val USUAL_JUMP_PRICE = 11_000
private const val JUMP_DISTANCE = 100.0
private val PRICE_LIFETIME = 1.hours
private val NEIGHBOUR_LIFETIME = 24.hours
private val SCOUT_WAIT = 5.minutes
private val SAVING_WAIT = 30.minutes
private val IDLE_WAIT = 1.hours

class Region(
    private val home: String,
    private val gates: Map<String, String>,
    private val maps: Map<String, SystemMap>,
    val jumpPrice: Int,
) {
    val neighbours = maps.filterKeys { it != home }

    fun gateOf(system: String): String = gates.getValue(system)

    fun trip(
        from: String,
        to: String,
    ): Trip {
        val (start, end) = systemOf(from) to systemOf(to)
        if (start == end) return Trip(maps.getValue(start).distance(from, to))
        val jumps = if (start == home || end == home) 1 else 2
        val flights = maps.getValue(start).distance(from, gateOf(start)) + maps.getValue(end).distance(gateOf(end), to)
        return Trip(flights + jumps * JUMP_DISTANCE, jumps * jumpPrice)
    }
}

@Component
class JumpTradingRoutine(
    private val operations: ShipOperations,
    private val atlas: SystemAtlas,
    private val prices: MarketPriceService,
    private val seller: CargoSeller,
    private val trading: TradingRoutine,
) : BotRoutine {
    override val task = BotTask.JUMP_TRADING

    override suspend fun step(
        ship: Ship,
        token: String,
    ): BotStep {
        if (ship.cargo.capacity == 0) return BotStep("The ship has no cargo hold", IDLE_WAIT)
        val home = ship.nav.systemSymbol
        val map = atlas.map(home)
        val gate = map.gate ?: return BotStep("This system has no jump gate", IDLE_WAIT)
        if (gate.isUnderConstruction) return BotStep("The jump gate at ${gate.symbol} is under construction", IDLE_WAIT)
        val connected = atlas.connections(gate.symbol).associateBy(::systemOf)
        val neighbours =
            connected.mapValues { (system, _) -> atlas.map(system) }.filterValues { it.gate?.isUnderConstruction == false }
        if (neighbours.isEmpty()) return BotStep("No open jump gate is connected to ${gate.symbol}", IDLE_WAIT)

        val maps = neighbours + (home to map)
        val known = knownPrices(maps)
        val jumpPrice = known.filter { it.tradeSymbol == ANTIMATTER }.maxOfOrNull { it.purchasePrice } ?: USUAL_JUMP_PRICE
        val region = Region(home, connected + (home to gate.symbol), maps, jumpPrice)
        val credits = operations.agent(token).credits
        betterMarket(ship, region, known, credits)?.let { return jump(ship, region, systemOf(it), token) }
        seller.unload(ship, token)?.let { return it }

        val budget = (credits / 2).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val here = ship.nav.waypointSymbol

        fun route(offers: List<MarketPrice>) = bestRoute(offers, here, ship.freeSpace, budget, region::trip)
        val route = route(known) ?: return explore(ship, map, region, known, budget, token)
        if (systemOf(route.from) != home) return jump(ship, region, systemOf(route.from), token)
        return trading.load(ship, route, token) { route(knownPrices(maps)) }
    }

    private suspend fun knownPrices(maps: Map<String, SystemMap>) =
        maps.flatMap { (system, map) ->
            val markets = map.posts.map { it.waypoint.symbol }
            prices.inSystem(system).filter { it.waypointSymbol in markets }
        }

    private fun betterMarket(
        ship: Ship,
        region: Region,
        known: List<MarketPrice>,
        credits: Long,
    ): String? {
        val here = ship.nav.waypointSymbol
        val item =
            ship.cargo.inventory
                .filter { !isEquipment(it.symbol.value) }
                .maxByOrNull { it.units } ?: return null
        val best =
            known
                .filter { it.tradeSymbol == item.symbol.value && region.trip(here, it.waypointSymbol).toll <= credits }
                .maxByOrNull { it.sellPrice.toLong() * item.units - region.trip(here, it.waypointSymbol).toll }
        return best?.waypointSymbol?.takeIf { systemOf(it) != ship.nav.systemSymbol }
    }

    private suspend fun jump(
        ship: Ship,
        region: Region,
        system: String,
        token: String,
    ): BotStep {
        val gate = region.gateOf(ship.nav.systemSymbol)
        if (gate != ship.nav.waypointSymbol) return operations.travel(ship, gate, token)
        val cooldown = ship.cooldown.remainingSeconds
        if (cooldown > 0) return BotStep("Waiting for the cooldown", (cooldown + 1).seconds)
        operations.orbit(ship, token)
        operations.jump(ship, region.gateOf(system), token)
        return BotStep("Jumped to $system")
    }

    private suspend fun explore(
        ship: Ship,
        map: SystemMap,
        region: Region,
        known: List<MarketPrice>,
        budget: Int,
        token: String,
    ): BotStep {
        val here = ship.nav.waypointSymbol
        val uncharted = map.uncharted.minByOrNull { map.distance(here, it) }
        if (uncharted == here) return chart(ship, token)
        if (uncharted != null) return operations.travel(ship, uncharted, token)
        trading.visitOldest(ship, map, known, PRICE_LIFETIME, token)?.let { return it }

        val fresh = Instant.now().minus(NEIGHBOUR_LIFETIME.toJavaDuration())
        val seen = known.groupBy { it.systemSymbol }.mapValues { (_, offers) -> offers.maxOf { it.observedAt } }
        val target =
            region.neighbours
                .filterValues { it.posts.isNotEmpty() || it.uncharted.isNotEmpty() }
                .keys
                .filter { seen[it]?.isAfter(fresh) != true }
                .minByOrNull { seen[it] ?: Instant.EPOCH }
                ?: return BotStep("No profitable route, prices are current", SCOUT_WAIT)
        if (budget < region.jumpPrice) return BotStep("Not enough credits for a jump", SAVING_WAIT)
        return jump(ship, region, target, token)
    }

    private suspend fun chart(
        ship: Ship,
        token: String,
    ): BotStep {
        try {
            operations.chart(ship, token)
        } finally {
            atlas.forget(ship.nav.systemSymbol)
        }
        return BotStep("Charted ${ship.nav.waypointSymbol}")
    }
}
