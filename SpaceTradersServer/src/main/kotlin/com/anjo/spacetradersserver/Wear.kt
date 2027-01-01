package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.ConditionEvent
import com.anjo.spacetradersserver.model.Ship

private const val EVENT_CHANCE = 0.05
private const val MIN_DAMAGE = 0.005
private const val MAX_DAMAGE = 0.04
private val EVENTS =
    listOf(
        "FRAME" to "HULL_MICROMETEORITE_STRIKES",
        "FRAME" to "STRUCTURAL_STRESS_FRACTURES",
        "REACTOR" to "REACTOR_OVERLOAD",
        "REACTOR" to "COOLANT_LEAK",
        "ENGINE" to "THRUSTER_NOZZLE_WEAR",
        "ENGINE" to "FUEL_EFFICIENCY_DEGRADATION",
    )

fun Turn.strain(ship: Ship): Pair<Ship, List<ConditionEvent>> {
    if (random.nextDouble() >= EVENT_CHANCE) return ship to emptyList()
    val (component, symbol) = EVENTS.random(random)
    val damage = random.nextDouble(MIN_DAMAGE, MAX_DAMAGE)

    fun Double.damaged() = (this - damage).coerceAtLeast(0.0)
    val damaged =
        when (component) {
            "FRAME" -> ship.copy(frame = ship.frame.copy(condition = ship.frame.condition.damaged()))
            "REACTOR" -> ship.copy(reactor = ship.reactor.copy(condition = ship.reactor.condition.damaged()))
            else -> ship.copy(engine = ship.engine.copy(condition = ship.engine.condition.damaged()))
        }
    val text = described(symbol, "Ship event")
    return damaged to listOf(ConditionEvent(symbol, component, text.name, text.description))
}
