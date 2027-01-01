package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.ConditionEvent
import com.anjo.spacetradersserver.model.Fuel
import com.anjo.spacetradersserver.model.FuelConsumed
import com.anjo.spacetradersserver.model.MarketTransaction
import com.anjo.spacetradersserver.model.Nav
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Route
import com.anjo.spacetradersserver.model.RouteWaypoint
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.TransactionType
import com.anjo.spacetradersserver.model.Waypoint
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.DurationUnit

private const val BASE_TRAVEL_SECONDS = 15
private const val FUEL_PER_UNIT = 100
private const val JUMP_COOLDOWN_SECONDS = 60

data class Flight(
    val ship: Ship,
    val events: List<ConditionEvent>,
)

private fun Turn.travel(
    ship: Ship,
    target: RouteWaypoint,
): Flight {
    val rule = settings.flightModes.getValue(ship.nav.flightMode)
    val origin = routeWaypoint(ship.nav.waypointSymbol)
    val length = length(origin, target)
    val fuel = if (ship.fuel.capacity == 0) 0 else max(1, (length * rule.fuelPerDistance).roundToInt())
    if (fuel > ship.fuel.current) gameError(4203, "The flight needs $fuel fuel, ship ${ship.symbol} has ${ship.fuel.current}")
    val seconds = length * rule.timeMultiplier / ship.engine.speed + BASE_TRAVEL_SECONDS
    val route = Route(target, origin, now, now + scaled(seconds.roundToInt().toDouble()))
    val nav = Nav(target.systemSymbol, target.symbol, route, NavStatus.IN_TRANSIT, ship.nav.flightMode)
    val left = Fuel(ship.fuel.current - fuel, ship.fuel.capacity, FuelConsumed(fuel, now))
    val (strained, events) = strain(ship)
    return Flight(save(strained.copy(nav = nav, fuel = left)), events)
}

private fun Turn.destination(symbol: String): RouteWaypoint =
    if (find(Kinds.waypoint, symbol) == null) gameError(4201, "Destination $symbol is an invalid waypoint") else routeWaypoint(symbol)

fun Turn.navigate(
    ship: Ship,
    destination: String,
): Flight {
    ship.requireOrbit()
    val target = destination(destination)
    if (target.systemSymbol != ship.nav.systemSymbol) gameError(4202, "Waypoint $destination is in another system")
    if (destination == ship.nav.waypointSymbol) gameError(4204, "Ship ${ship.symbol} is already at $destination")
    return travel(ship, target)
}

fun Turn.warp(
    ship: Ship,
    destination: String,
): Flight {
    ship.requireOrbit()
    val range = ship.modules.filter { "WARP_DRIVE" in it.symbol }.maxOfOrNull { it.range ?: 0 }
    if (range == null) gameError(4241, "Ship ${ship.symbol} has no warp drive")
    val target = destination(destination)
    if (target.systemSymbol == ship.nav.systemSymbol) gameError(4235, "Waypoint $destination is in the same system")
    val length = systemDistance(ship.nav.systemSymbol, target.systemSymbol)
    if (length > range) gameError(4201, "The warp drive reaches $range, the distance is ${length.roundToInt()}")
    return travel(ship, target)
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
    val gate = find(Kinds.gate, here) ?: gameError(4254, "Waypoint $here has no jump gate")
    if (destination !in gate.connections) gameError(4255, "The jump gate at $here is not connected to $destination")
    if (waypoint(here).isUnderConstruction) gameError(4256, "The jump gate at $here is under construction")
    if (waypoint(destination).isUnderConstruction) gameError(4262, "The jump gate at $destination is under construction")
    val (agent, transaction) = buy(ship, "ANTIMATTER", 1)
    val target = routeWaypoint(destination)
    val nav = Nav(target.systemSymbol, destination, Route(target, routeWaypoint(here), now, now), NavStatus.IN_ORBIT, ship.nav.flightMode)
    val length = systemDistance(ship.nav.systemSymbol, target.systemSymbol).roundToInt()
    return Jump(save(ship.copy(nav = nav, cooldown = cooldown(ship, JUMP_COOLDOWN_SECONDS + length))), transaction, agent)
}

fun Turn.setFlightMode(
    ship: Ship,
    mode: String?,
): Ship {
    if (mode == null) return ship
    if (mode !in settings.flightModes) invalidInput("Flight mode $mode does not exist")
    if (ship.nav.status == NavStatus.IN_TRANSIT) return hurry(ship, mode)
    return save(ship.copy(nav = ship.nav.copy(flightMode = mode)))
}

private fun Turn.hurry(
    ship: Ship,
    mode: String,
): Ship {
    val current = settings.flightModes.getValue(ship.nav.flightMode)
    val next = settings.flightModes.getValue(mode)
    if (next.timeMultiplier > current.timeMultiplier) gameError(4269, "Ship ${ship.symbol} cannot slow down in transit")
    val route = ship.nav.route
    val secondsLeft = (route.arrival - now).toDouble(DurationUnit.SECONDS) * settings.timeScale
    val distanceLeft = minOf(length(route.origin, route.destination).toDouble(), secondsLeft * ship.engine.speed / current.timeMultiplier)
    val extra = (distanceLeft * (next.fuelPerDistance - current.fuelPerDistance)).roundToInt().coerceAtLeast(0)
    val fuel = if (ship.fuel.capacity == 0) 0 else extra
    if (fuel > ship.fuel.current) gameError(4203, "The change needs $fuel fuel, ship ${ship.symbol} has ${ship.fuel.current}")
    val saved = distanceLeft * (current.timeMultiplier - next.timeMultiplier) / ship.engine.speed
    val arrival = minOf(route.arrival, now + scaled(secondsLeft - saved))
    val nav = ship.nav.copy(route = route.copy(arrival = arrival), flightMode = mode)
    return save(ship.copy(nav = nav, fuel = Fuel(ship.fuel.current - fuel, ship.fuel.capacity, FuelConsumed(fuel, now))))
}

private fun Turn.length(
    from: RouteWaypoint,
    to: RouteWaypoint,
): Int {
    val distance =
        if (from.systemSymbol ==
            to.systemSymbol
        ) {
            distance(from.x, from.y, to.x, to.y)
        } else {
            systemDistance(from.systemSymbol, to.systemSymbol)
        }
    return max(1.0, distance).roundToInt()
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
        return Refuelled(saved, agent(ship.owner).agent, transaction(ship, "FUEL", TransactionType.PURCHASE, goods, 0))
    }
    val (agent, transaction) = buy(ship, "FUEL", goods)
    return Refuelled(save(fuelled), agent, transaction)
}
