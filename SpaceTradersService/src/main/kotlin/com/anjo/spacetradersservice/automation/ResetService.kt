package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.exception.SpaceTraderException
import com.anjo.spacetradersservice.generated.models.FactionSymbol
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import com.anjo.spacetradersservice.model.AutomaticRegistration
import com.anjo.spacetradersservice.repository.AutomaticRegistrationRepository
import com.anjo.spacetradersservice.service.MarketPriceService
import com.anjo.spacetradersservice.service.RegisterService
import com.anjo.spacetradersservice.service.RegisteredAgentService
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClientException
import java.time.Instant

private val logger = KotlinLogging.logger {}

@Service
class ResetService(
    private val registrations: AutomaticRegistrationRepository,
    private val registeredAgents: RegisteredAgentService,
    private val registerService: RegisterService,
    private val prices: MarketPriceService,
    private val atlas: SystemAtlas,
) {
    suspend fun find(ownerSub: String): AutomaticRegistration? = withContext(Dispatchers.IO) { registrations.findByIdOrNull(ownerSub) }

    suspend fun enable(
        ownerSub: String,
        symbol: String,
        faction: String,
    ): AutomaticRegistration = withContext(Dispatchers.IO) { registrations.save(AutomaticRegistration(ownerSub, symbol, faction)) }

    suspend fun disable(ownerSub: String) {
        withContext(Dispatchers.IO) { registrations.deleteById(ownerSub) }
    }

    suspend fun handleRejectedToken(ownerSub: String) {
        val nextReset =
            try {
                registerService.fetchNextReset()
            } catch (e: WebClientException) {
                logger.warn { "Could not check for a server reset: ${e.message}" }
                return
            }
        if (registeredAgents.forgetAfterEarlyReset(ownerSub, nextReset)) {
            logger.info { "The server was reset before the announced date, the stored agent is gone" }
            registerMissingAgents()
        }
    }

    suspend fun registerMissingAgents() {
        withContext(Dispatchers.IO) { registrations.findAll().toList() }
            .forEach { register(it) }
    }

    private suspend fun register(registration: AutomaticRegistration) {
        try {
            if (registerService.hasPlayableAgent(registration.ownerSub)) return
            val request = RegisterRequest(FactionSymbol.valueOf(registration.faction), registration.symbol)
            val startedAt = Instant.now()
            registerService.registerNewUser(request, registration.ownerSub)
            prices.forgetBefore(startedAt)
            atlas.clear()
            logger.info { "Registered agent ${registration.symbol} after a server reset" }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SpaceTraderException) {
            logger.warn { "Could not register agent ${registration.symbol}: ${e.message}" }
        } catch (e: WebClientException) {
            logger.warn { "Could not register agent ${registration.symbol}: ${e.message}" }
        }
    }
}
