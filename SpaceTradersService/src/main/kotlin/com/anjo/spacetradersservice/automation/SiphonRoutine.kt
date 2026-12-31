package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.generated.models.WaypointType
import com.anjo.spacetradersservice.model.BotTask
import org.springframework.stereotype.Component
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private val IDLE_WAIT = 1.hours

fun Ship.canSiphon(): Boolean = cargo.capacity > 0 && mounts.any { it.symbol.value.startsWith("MOUNT_GAS_SIPHON") }

@Component
class SiphonRoutine(
    private val operations: ShipOperations,
    private val atlas: SystemAtlas,
    private val seller: CargoSeller,
    private val contracts: ContractDesk,
) : BotRoutine {
    override val task = BotTask.SIPHONING

    override suspend fun step(
        ship: Ship,
        token: String,
    ): BotStep {
        if (!ship.canSiphon()) return BotStep("The ship needs a gas siphon and a cargo hold", IDLE_WAIT)
        val atGiant = ship.nav.route.destination.type == WaypointType.GAS_GIANT
        if (atGiant && ship.freeSpace > 0) return siphon(ship, token)
        if (ship.cargo.units > 0) {
            val unloading = contracts.deliverCarried(ship, token) ?: seller.unload(ship, token)
            if (unloading != null) return unloading
        }
        if (atGiant) return BotStep("The hold is full of equipment", IDLE_WAIT)
        val map = atlas.map(ship.nav.systemSymbol)
        val giant =
            map.waypoints
                .filter { it.type == WaypointType.GAS_GIANT }
                .minByOrNull { map.distance(ship.nav.waypointSymbol, it.symbol) }
                ?: return BotStep("This system has no gas giant", IDLE_WAIT)
        return operations.travel(ship, giant.symbol, token)
    }

    private suspend fun siphon(
        ship: Ship,
        token: String,
    ): BotStep {
        operations.orbit(ship, token)
        val cooldown = ship.cooldown.remainingSeconds
        if (cooldown > 0) return BotStep("Waiting for the cooldown", (cooldown + 1).seconds)
        val result = operations.siphon(ship, token)
        val yield = result.siphon.yield
        return BotStep(
            "Siphoned ${yield.units} ${yield.symbol.value}, cargo ${result.cargo.units} of ${result.cargo.capacity}",
            (result.cooldown.remainingSeconds + 1).seconds,
        )
    }
}
