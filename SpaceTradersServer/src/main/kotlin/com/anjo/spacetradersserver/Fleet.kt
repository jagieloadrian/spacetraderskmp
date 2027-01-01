package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Cargo
import com.anjo.spacetradersserver.model.CargoItem
import com.anjo.spacetradersserver.model.Cooldown
import com.anjo.spacetradersserver.model.Crew
import com.anjo.spacetradersserver.model.Fuel
import com.anjo.spacetradersserver.model.FuelConsumed
import com.anjo.spacetradersserver.model.Module
import com.anjo.spacetradersserver.model.Nav
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Registration
import com.anjo.spacetradersserver.model.Route
import com.anjo.spacetradersserver.model.RouteWaypoint
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.StarSystem
import com.anjo.spacetradersserver.model.Waypoint
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlin.math.ceil
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

private const val MILLIS = 1000

val Ship.owner: String get() = symbol.substringBeforeLast('-')
val Ship.freeSpace: Int get() = cargo.capacity - cargo.units

fun Ship.unitsOf(good: String): Int =
    cargo.inventory
        .firstOrNull { it.symbol == good }
        ?.units ?: 0

fun Turn.buildShip(
    owner: String,
    type: String,
    at: String,
    status: NavStatus,
): Ship {
    val model = Catalog.ships[type] ?: invalidInput("Ship type $type does not exist")
    val record = agent(owner)
    val number = record.shipsBuilt + 1
    val symbol = "$owner-${number.toString(16).uppercase()}"
    val here = routeWaypoint(at)
    val ship =
        Ship(
            symbol,
            Registration(symbol, record.agent.startingFaction, model.role),
            Nav(here.systemSymbol, at, Route(here, here, now, now), status, "CRUISE"),
            Crew(model.crew, model.crew, maxOf(model.crew, model.modules.filter { "QUARTERS" in it.symbol }.sumOf { it.capacity ?: 0 })),
            model.frame,
            model.reactor,
            model.engine,
            Cooldown(symbol),
            model.modules,
            model.mounts,
            Cargo(capacityOf(model.modules)),
            Fuel(model.frame.fuelCapacity, model.frame.fuelCapacity, FuelConsumed(0, now)),
        )
    save(record.copy(shipsBuilt = number, agent = record.agent.copy(shipCount = record.agent.shipCount + 1)))
    return save(ship)
}

fun capacityOf(modules: List<Module>) = modules.filter { "CARGO_HOLD" in it.symbol }.sumOf { it.capacity ?: 0 }

fun Turn.fleet(owner: String): List<Ship> =
    all(Kinds.ship)
        .values
        .filter { it.owner == owner }
        .sortedBy { it.symbol.substringAfterLast('-').toInt(16) }
        .map(::reconcile)

fun Turn.ship(
    owner: String,
    symbol: String,
): Ship {
    val ship =
        find(Kinds.ship, symbol)?.takeIf { it.owner == owner }
            ?: gameError(403, "Agent $owner does not own or cannot access ship $symbol", HttpStatusCode.Forbidden)
    return reconcile(ship)
}

fun Turn.reconcile(ship: Ship): Ship {
    val arrived = ship.nav.status == NavStatus.IN_TRANSIT && ship.nav.route.arrival <= now
    val left = ship.cooldown.expiration?.let { ceil((it - now).toDouble(DurationUnit.SECONDS)).toInt() } ?: 0
    val cooldown = if (left > 0) ship.cooldown.copy(remainingSeconds = left) else Cooldown(ship.symbol)
    return ship.copy(nav = if (arrived) ship.nav.copy(status = NavStatus.IN_ORBIT) else ship.nav, cooldown = cooldown)
}

fun Turn.save(ship: Ship): Ship = ship.also { put(Kinds.ship, it.symbol, it) }

fun Turn.waypoint(symbol: String): Waypoint = find(Kinds.waypoint, symbol)?.let(::withModifiers) ?: notFound("Waypoint $symbol")

fun Turn.system(symbol: String): StarSystem = find(Kinds.system, symbol) ?: notFound("System $symbol")

fun Turn.routeWaypoint(symbol: String): RouteWaypoint =
    waypoint(symbol).let { RouteWaypoint(it.symbol, it.type, it.systemSymbol, it.x, it.y) }

fun Ship.requireArrived() {
    if (nav.status == NavStatus.IN_TRANSIT) {
        gameError(4214, "Ship $symbol is in transit to ${nav.waypointSymbol} and arrives at ${nav.route.arrival}")
    }
}

fun Ship.requireOrbit() {
    requireArrived()
    if (nav.status != NavStatus.IN_ORBIT) gameError(4236, "Ship $symbol must be in orbit")
}

fun Ship.requireDocked() {
    requireArrived()
    if (nav.status != NavStatus.DOCKED) gameError(4244, "Ship $symbol must be docked")
}

fun Ship.requireReady() {
    if (cooldown.remainingSeconds > 0) {
        val data = buildJsonObject { put("cooldown", gameJson.encodeToJsonElement(cooldown)) }
        throw GameException(4000, "Ship $symbol is on cooldown for ${cooldown.remainingSeconds} seconds", HttpStatusCode.Conflict, data)
    }
}

fun Turn.scaled(seconds: Double) = maxOf(MILLIS, (seconds * MILLIS / settings.timeScale).toInt()).milliseconds

fun Turn.cooldown(
    ship: Ship,
    seconds: Int,
): Cooldown {
    val total = ceil(scaled(seconds.toDouble()).toDouble(DurationUnit.SECONDS)).toInt()
    return Cooldown(ship.symbol, total, total, now + total.seconds)
}

fun Turn.moor(
    ship: Ship,
    status: NavStatus,
): Ship {
    ship.requireArrived()
    return save(ship.copy(nav = ship.nav.copy(status = status)))
}

fun Ship.load(
    good: String,
    units: Int,
): Ship {
    requireUnits(units)
    if (units > freeSpace) gameError(4217, "Ship $symbol has space for $freeSpace units, $units do not fit")
    val text = described(good)
    val item = CargoItem(good, text.name, text.description, unitsOf(good) + units)
    val inventory = cargo.inventory.filter { it.symbol != good } + item
    return copy(cargo = cargo.copy(units = cargo.units + units, inventory = inventory))
}

fun Ship.unload(
    good: String,
    units: Int,
): Ship {
    requireUnits(units)
    val carried = unitsOf(good)
    if (carried == 0) gameError(4218, "Ship $symbol carries no $good")
    if (units > carried) gameError(4219, "Ship $symbol carries $carried $good, $units are needed")
    val inventory =
        cargo.inventory.mapNotNull {
            if (it.symbol !=
                good
            ) {
                it
            } else {
                it.copy(units = carried - units).takeIf { left -> left.units > 0 }
            }
        }
    return copy(cargo = cargo.copy(units = cargo.units - units, inventory = inventory))
}

fun requireUnits(units: Int) {
    if (units <= 0) invalidInput("The number of units must be positive")
}

fun Turn.transfer(
    ship: Ship,
    targetSymbol: String,
    good: String,
    units: Int,
): Ship {
    if (targetSymbol == ship.symbol) gameError(4233, "A ship cannot transfer cargo to itself")
    val target = fleet(ship.owner).firstOrNull { it.symbol == targetSymbol } ?: gameError(4231, "Ship $targetSymbol was not found")
    ship.requireArrived()
    target.requireArrived()
    if (target.nav.waypointSymbol != ship.nav.waypointSymbol) gameError(4234, "Both ships must be at the same waypoint")
    if (target.nav.status != ship.nav.status) gameError(4271, "Both ships must be docked or both in orbit")
    save(target.load(good, units))
    return save(ship.unload(good, units))
}

fun Turn.jettison(
    ship: Ship,
    good: String,
    units: Int,
): Ship {
    ship.requireArrived()
    requireUnits(units)
    return if (ship.unitsOf(good) == 0) ship else save(ship.unload(good, units))
}
