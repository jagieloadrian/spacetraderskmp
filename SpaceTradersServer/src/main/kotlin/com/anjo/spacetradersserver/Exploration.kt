package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Chart
import com.anjo.spacetradersserver.model.Construction
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.ScannedShip
import com.anjo.spacetradersserver.model.ScannedSystem
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.Symbol
import com.anjo.spacetradersserver.model.Waypoint
import kotlin.math.roundToInt

private const val CHART_REWARD = 1500
private const val SCAN_COOLDOWN = 70
private const val SCANNED_SYSTEMS = 10

fun Waypoint.asSeen(): Waypoint = if (chart == null) copy(traits = traits.filter { it.symbol == "UNCHARTED" }) else this

fun Turn.waypointsOf(system: String): List<Waypoint> = system(system).waypoints.map { waypoint(it.symbol).asSeen() }

data class Charted(
    val waypoint: Waypoint,
    val chart: Chart,
    val agent: Agent,
)

fun Turn.chart(ship: Ship): Charted {
    ship.requireArrived()
    val record = checkNotNull(find(Kinds.waypoint, ship.nav.waypointSymbol))
    if (record.waypoint.chart != null) gameError(4230, "Waypoint ${record.waypoint.symbol} is already charted")
    val chart = Chart(record.waypoint.symbol, ship.owner, now)
    val waypoint = record.waypoint.copy(chart = chart, traits = record.waypoint.traits.filter { it.symbol != "UNCHARTED" })
    put(Kinds.waypoint, waypoint.symbol, record.copy(waypoint = waypoint))
    val agent = earn(ship.owner, CHART_REWARD)
    save(agent(ship.owner).let { it.copy(charts = it.charts + 1) })
    return Charted(waypoint, chart, agent)
}

fun Turn.scan(ship: Ship): Ship {
    ship.requireOrbit()
    ship.requireReady()
    if (ship.mounts.none { "SENSOR_ARRAY" in it.symbol }) gameError(4215, "Ship ${ship.symbol} has no sensor array")
    return save(ship.copy(cooldown = cooldown(ship, SCAN_COOLDOWN)))
}

fun Turn.nearbySystems(ship: Ship): List<ScannedSystem> {
    val here = system(ship.nav.systemSymbol)
    return all(Kinds.system)
        .values
        .filter { it.symbol != here.symbol }
        .map { ScannedSystem(it.symbol, it.sectorSymbol, it.type, it.x, it.y, distance(here.x, here.y, it.x, it.y).roundToInt()) }
        .sortedBy { it.distance }
        .take(SCANNED_SYSTEMS)
}

fun Turn.nearbyShips(ship: Ship): List<ScannedShip> =
    all(Kinds.ship)
        .values
        .map(::reconcile)
        .filter { it.symbol != ship.symbol && it.nav.status != NavStatus.IN_TRANSIT && it.nav.waypointSymbol == ship.nav.waypointSymbol }
        .map { other ->
            ScannedShip(
                other.symbol,
                other.registration,
                other.nav,
                Symbol(other.frame.symbol),
                Symbol(other.reactor.symbol),
                Symbol(other.engine.symbol),
                other.mounts.map { Symbol(it.symbol) },
            )
        }

fun Turn.construction(symbol: String): Construction {
    waypoint(symbol)
    return find(Kinds.construction, symbol) ?: Construction(symbol, emptyList(), isComplete = true)
}

fun Turn.supplyConstruction(
    owner: String,
    symbol: String,
    shipSymbol: String,
    good: String,
    units: Int,
): Pair<Construction, Ship> {
    val construction = construction(symbol)
    val ship = ship(owner, shipSymbol)
    ship.requireDocked()
    if (ship.unitsOf(good) == 0) gameError(4218, "Ship $shipSymbol carries no $good")
    if (ship.nav.waypointSymbol != symbol) gameError(4802, "Ship $shipSymbol is not at $symbol")
    val material = construction.materials.firstOrNull { it.tradeSymbol == good } ?: gameError(4800, "$good is not needed at $symbol")
    val missing = material.required - material.fulfilled
    if (units > missing) gameError(4801, "Only $missing more $good are needed at $symbol")
    val unloaded = save(ship.unload(good, units))
    val materials = construction.materials.map { if (it == material) it.copy(fulfilled = it.fulfilled + units) else it }
    val updated = Construction(symbol, materials, isComplete = materials.all { it.fulfilled >= it.required })
    put(Kinds.construction, symbol, updated)
    if (updated.isComplete) finishConstruction(symbol)
    return updated to unloaded
}

private fun Turn.finishConstruction(symbol: String) {
    val record = checkNotNull(find(Kinds.waypoint, symbol))
    val traits = record.waypoint.traits.filter { it.symbol != "UNDER_CONSTRUCTION" }
    put(Kinds.waypoint, symbol, record.copy(waypoint = record.waypoint.copy(traits = traits, isUnderConstruction = false)))
}
