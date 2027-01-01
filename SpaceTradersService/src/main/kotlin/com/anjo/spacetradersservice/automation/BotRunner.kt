package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.exception.parseGameError
import com.anjo.spacetradersservice.generated.models.ShipNavStatus
import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.service.RegisteredAgentService
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClientRequestException
import org.springframework.web.reactive.function.client.WebClientResponseException
import tools.jackson.databind.ObjectMapper
import kotlin.time.Duration.Companion.minutes

private val logger = KotlinLogging.logger {}

private val RETRY_WAIT = 1.minutes
private val FAILURE_WAIT = 5.minutes

@Component
class BotRunner(
    private val registeredAgents: RegisteredAgentService,
    private val operations: ShipOperations,
    private val resets: ResetService,
    private val objectMapper: ObjectMapper,
    routines: List<BotRoutine>,
) {
    private val routines = routines.associateBy { it.task }

    suspend fun step(
        ownerSub: String,
        shipSymbol: String,
        task: BotTask,
    ): BotStep =
        try {
            answeredStep(ownerSub, shipSymbol, task)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error(e) { "Bot of ship $shipSymbol failed" }
            BotStep("Stopped by an unexpected error, trying again", FAILURE_WAIT)
        }

    private suspend fun answeredStep(
        ownerSub: String,
        shipSymbol: String,
        task: BotTask,
    ): BotStep =
        try {
            nextStep(ownerSub, shipSymbol, task)
        } catch (e: WebClientResponseException) {
            refused(e, ownerSub)
        } catch (_: WebClientRequestException) {
            BotStep("The game is not available, trying again", RETRY_WAIT)
        }

    private suspend fun nextStep(
        ownerSub: String,
        shipSymbol: String,
        task: BotTask,
    ): BotStep {
        val token =
            registeredAgents.findActiveToken(ownerSub)
                ?: return BotStep("Waiting for an agent in the current server reset", RETRY_WAIT)
        val ship = operations.ship(shipSymbol, token)
        if (ship.nav.status == ShipNavStatus.IN_TRANSIT) {
            return BotStep(
                "Flying to ${ship.nav.route.destination.symbol}",
                timeUntil(
                    ship.nav.route.arrival
                        .toInstant(),
                ),
            )
        }
        return routines.getValue(task).step(ship, token)
    }

    private suspend fun refused(
        response: WebClientResponseException,
        ownerSub: String,
    ): BotStep =
        when {
            response.statusCode == HttpStatus.UNAUTHORIZED -> {
                resets.handleRejectedToken(ownerSub)
                BotStep("The game rejected the agent token", RETRY_WAIT)
            }

            response.statusCode == HttpStatus.FORBIDDEN && response.isShipRequest() -> {
                BotStep("The ship does not exist", finished = true)
            }

            else -> {
                BotStep("The game refused: ${parseGameError(response, objectMapper).message}", RETRY_WAIT)
            }
        }
}

private fun WebClientResponseException.isShipRequest() =
    request
        ?.uri
        ?.path
        ?.substringBeforeLast('/')
        ?.endsWith("/my/ships") == true
