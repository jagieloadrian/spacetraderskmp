package com.anjo.spacetradersserver

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

private const val BASE_TRAVEL_SECONDS = 15
private const val FUEL_PER_UNIT = 100
private const val WEAR_PER_DISTANCE = 0.00004
private const val INTEGRITY_SHARE = 0.1
private const val JUMP_COOLDOWN_SECONDS = 60

private fun Turn.travel(
    ship: Ship,
    target: RouteWaypoint,
    distance: Double,
): Ship {
    val rule = settings.flightModes.getValue(ship.nav.flightMode)
    val length = max(1.0, distance).roundToInt()
    val fuel = if (ship.fuel.capacity == 0) 0 else max(1, (length * rule.fuelPerDistance).roundToInt())
    if (fuel > ship.fuel.current) gameError(4203, "The flight needs $fuel fuel, ship ${ship.symbol} has ${ship.fuel.current}")
    val seconds = length * rule.timeMultiplier / ship.engine.speed + BASE_TRAVEL_SECONDS
    val route = Route(target, routeWaypoint(ship.nav.waypointSymbol), now, now + scaled(seconds))
    val nav = Nav(target.systemSymbol, target.symbol, route, "IN_TRANSIT", ship.nav.flightMode)
    val left = Fuel(ship.fuel.current - fuel, ship.fuel.capacity, FuelConsumed(fuel, now))
    return save(ship.worn(length).copy(nav = nav, fuel = left))
}

private fun Ship.worn(distance: Int): Ship {
    val wear = distance * WEAR_PER_DISTANCE

    fun condition(value: Double) = max(0.0, value - wear)

    fun integrity(value: Double) = max(0.0, value - wear * INTEGRITY_SHARE)
    return copy(
        frame = frame.copy(condition = condition(frame.condition), integrity = integrity(frame.integrity)),
        reactor = reactor.copy(condition = condition(reactor.condition), integrity = integrity(reactor.integrity)),
        engine = engine.copy(condition = condition(engine.condition), integrity = integrity(engine.integrity)),
    )
}

fun Turn.navigate(
    ship: Ship,
    destination: String,
): Ship {
    ship.requireOrbit()
    val target = routeWaypoint(destination)
    if (target.systemSymbol != ship.nav.systemSymbol) gameError(4202, "Waypoint $destination is in another system")
    if (destination == ship.nav.waypointSymbol) gameError(4204, "Ship ${ship.symbol} is already at $destination")
    val here = routeWaypoint(ship.nav.waypointSymbol)
    return travel(ship, target, distance(here.x, here.y, target.x, target.y))
}

fun Turn.warp(
    ship: Ship,
    destination: String,
): Ship {
    ship.requireOrbit()
    val range = ship.modules.filter { "WARP_DRIVE" in it.symbol }.maxOfOrNull { it.range ?: 0 }
    if (range == null) gameError(4240, "Ship ${ship.symbol} has no warp drive")
    val target = routeWaypoint(destination)
    if (target.systemSymbol == ship.nav.systemSymbol) gameError(4241, "Waypoint $destination is in the same system")
    val length = systemDistance(ship.nav.systemSymbol, target.systemSymbol)
    if (length > range) gameError(4242, "The warp drive reaches $range, the distance is ${length.roundToInt()}")
    return travel(ship, target, length)
}

private fun Turn.systemDistance(
    from: String,
    to: String,
): Double {
    val start = system(from)
    val end = system(to)
    return distance(start.x, start.y, end.x, end.y)
}

data class Jump(
    val ship: Ship,
    val transaction: MarketTransaction,
    val agent: Agent,
)

fun Turn.jump(
    ship: Ship,
    destination: String,
): Jump {
    ship.requireOrbit()
    ship.requireReady()
    val here = ship.nav.waypointSymbol
    val gate = find(Kinds.gate, here) ?: gameError(4211, "Waypoint $here has no jump gate")
    if (destination !in gate.connections) gameError(4207, "The jump gate at $here is not connected to $destination")
    listOf(
        here,
        destination,
    ).forEach { if (waypoint(it).isUnderConstruction) gameError(4254, "The jump gate at $it is under construction") }
    val (agent, transaction) = buy(ship, "ANTIMATTER", 1)
    val target = routeWaypoint(destination)
    val nav = Nav(target.systemSymbol, destination, Route(target, routeWaypoint(here), now, now), "IN_ORBIT", ship.nav.flightMode)
    val length = systemDistance(ship.nav.systemSymbol, target.systemSymbol).roundToInt()
    return Jump(save(ship.copy(nav = nav, cooldown = cooldown(ship, JUMP_COOLDOWN_SECONDS + length))), transaction, agent)
}

fun Turn.setFlightMode(
    ship: Ship,
    mode: String?,
): Ship {
    if (mode == null) return ship
    if (mode !in settings.flightModes) gameError(422, "Flight mode $mode does not exist", UNPROCESSABLE)
    return save(ship.copy(nav = ship.nav.copy(flightMode = mode)))
}

data class Refuelled(
    val ship: Ship,
    val agent: Agent,
    val transaction: MarketTransaction,
)

fun Turn.refuel(
    ship: Ship,
    units: Int?,
    fromCargo: Boolean,
): Refuelled {
    ship.requireDocked()
    val missing = ship.fuel.capacity - ship.fuel.current
    units?.let(::requireUnits)
    val wanted = minOf(units ?: missing, missing)
    val goods = ceil(wanted.toDouble() / FUEL_PER_UNIT).toInt()
    val fuelled = ship.copy(fuel = ship.fuel.copy(current = ship.fuel.current + wanted))
    if (fromCargo) {
        val saved = save(if (goods == 0) fuelled else fuelled.unload("FUEL", goods))
        return Refuelled(saved, agent(ship.owner).agent, transaction(ship, "FUEL", "PURCHASE", goods, 0))
    }
    val (agent, transaction) = buy(ship, "FUEL", goods)
    return Refuelled(save(fuelled), agent, transaction)
}
