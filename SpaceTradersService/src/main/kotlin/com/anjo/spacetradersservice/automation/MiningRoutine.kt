package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.generated.models.Survey
import com.anjo.spacetradersservice.generated.models.WaypointType
import com.anjo.spacetradersservice.model.BotTask
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClientResponseException
import java.time.OffsetDateTime
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private val IDLE_WAIT = 1.hours
val ASTEROIDS = listOf(WaypointType.ENGINEERED_ASTEROID, WaypointType.ASTEROID, WaypointType.ASTEROID_FIELD)

fun Ship.canExtract(): Boolean = cargo.capacity > 0 && mounts.any { it.symbol.value.startsWith("MOUNT_MINING_LASER") }

private fun Ship.canSurvey(): Boolean = mounts.any { it.symbol.value.startsWith("MOUNT_SURVEYOR") }

@Component
class MiningRoutine(
    private val operations: ShipOperations,
    private val atlas: SystemAtlas,
    private val seller: CargoSeller,
    private val contracts: ContractDesk,
) : BotRoutine {
    override val task = BotTask.MINING

    private val surveys = ConcurrentHashMap<String, List<Survey>>()

    override suspend fun step(
        ship: Ship,
        token: String,
    ): BotStep {
        if (!ship.canExtract()) return BotStep("The ship needs a mining laser and a cargo hold", IDLE_WAIT)
        val atAsteroid = ship.nav.route.destination.type in ASTEROIDS
        if (atAsteroid && ship.freeSpace > 0) return mine(ship, token)
        if (ship.cargo.units > 0) {
            val unloading = contracts.deliverCarried(ship, token) ?: seller.unload(ship, token)
            if (unloading != null) return unloading
        }
        val asteroid = nearestAsteroid(ship) ?: return BotStep("This system has no asteroid to mine", IDLE_WAIT)
        if (asteroid == ship.nav.waypointSymbol) return BotStep("The hold is full of equipment", IDLE_WAIT)
        return operations.travel(ship, asteroid, token)
    }

    private suspend fun mine(
        ship: Ship,
        token: String,
    ): BotStep {
        operations.orbit(ship, token)
        val cooldown = ship.cooldown.remainingSeconds
        if (cooldown > 0) return BotStep("Waiting for the cooldown", (cooldown + 1).seconds)

        val here = ship.nav.waypointSymbol
        val valid = surveys[here].orEmpty().filter { it.expiration.isAfter(OffsetDateTime.now()) }
        if (valid.isEmpty() && ship.canSurvey()) {
            val result = operations.survey(ship, token)
            surveys[here] = preferContractGoods(ship, result.surveys, token)
            return BotStep("Surveyed $here", (result.cooldown.remainingSeconds + 1).seconds)
        }
        val survey = valid.firstOrNull()
        val result =
            try {
                survey?.let { operations.extract(ship, it, token) } ?: operations.extract(ship, token)
            } catch (e: WebClientResponseException) {
                if (survey != null) surveys.computeIfPresent(here) { _, known -> known - survey }
                throw e
            }
        val yield = result.extraction.yield
        return BotStep(
            "Extracted ${yield.units} ${yield.symbol.value}, cargo ${result.cargo.units} of ${result.cargo.capacity}",
            (result.cooldown.remainingSeconds + 1).seconds,
        )
    }

    private suspend fun preferContractGoods(
        ship: Ship,
        found: List<Survey>,
        token: String,
    ): List<Survey> {
        val wanted = contracts.wantedGood(ship, token)
        return found.sortedByDescending { survey -> survey.deposits.count { it.symbol == wanted } }
    }

    private suspend fun nearestAsteroid(ship: Ship): String? {
        val map = atlas.map(ship.nav.systemSymbol)
        val here = ship.nav.waypointSymbol
        return ASTEROIDS.firstNotNullOfOrNull { type ->
            map.waypoints
                .filter { it.type == type }
                .minByOrNull { map.distance(here, it.symbol) }
                ?.symbol
        }
    }
}
