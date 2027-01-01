package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.automation.SystemAtlas
import com.anjo.spacetradersservice.exception.AgentAlreadyRegisteredException
import com.anjo.spacetradersservice.exception.MissingAccountTokenException
import com.anjo.spacetradersservice.exception.NonSpaceTraderValidException
import com.anjo.spacetradersservice.exception.TokenNotSavedException
import com.anjo.spacetradersservice.generated.apis.GlobalApi
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import com.anjo.spacetradersservice.model.dto.RegistrationResult
import com.anjo.spacetradersservice.model.dto.toResult
import com.anjo.spacetradersservice.utils.prepareToken
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.springframework.core.NestedRuntimeException
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClientResponseException
import java.time.Instant
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.seconds

private val logger = KotlinLogging.logger {}

private const val SAVE_ATTEMPTS = 5
private val SAVE_WAIT = 2.seconds

@Service
class RegisterService(
    private val globalApi: GlobalApi,
    private val registeredAgentService: RegisteredAgentService,
    private val accountTokenService: AccountTokenService,
    private val agentsService: AgentsService,
    private val prices: MarketPriceService,
    private val atlas: SystemAtlas,
) {
    private val registration = Mutex()
    private var knownReset: Instant? = null

    suspend fun registerNewUser(
        request: RegisterRequest,
        ownerSub: String,
    ): RegistrationResult {
        val accountToken = accountTokenService.find() ?: throw MissingAccountTokenException("The account token is not configured")
        return registration.withLock {
            if (hasPlayableAgent(ownerSub)) {
                throw AgentAlreadyRegisteredException("You already have an agent in the current server reset")
            }
            val nextReset = fetchNextReset()
            if (nextReset.isBefore(Instant.now())) {
                throw NonSpaceTraderValidException("Non valid resetDate")
            }
            forgetOldUniverse(nextReset)
            withContext(NonCancellable) { registerAndSave(accountToken, request, ownerSub, nextReset) }
        }
    }

    suspend fun hasPlayableAgent(ownerSub: String): Boolean {
        val token = registeredAgentService.findActiveToken(ownerSub) ?: return false
        return !(isRejected(token) && registeredAgentService.forgetAfterEarlyReset(ownerSub, fetchNextReset()))
    }

    private suspend fun isRejected(token: String): Boolean =
        try {
            agentsService.getMyAgent(token)
            false
        } catch (_: WebClientResponseException.Unauthorized) {
            true
        }

    private suspend fun registerAndSave(
        accountToken: String,
        request: RegisterRequest,
        ownerSub: String,
        nextReset: Instant,
    ): RegistrationResult {
        val registered = globalApi.register(prepareToken(accountToken), request).awaitSingle().data
        retrying { registeredAgentService.save(ownerSub, registered.agent.symbol, registered.token, nextReset) }
        return registered.toResult()
    }

    private suspend fun retrying(save: suspend () -> Unit) {
        repeat(SAVE_ATTEMPTS) { attempt ->
            try {
                return save()
            } catch (e: NestedRuntimeException) {
                logger.error(e) { "Could not store the token of a new agent, attempt ${attempt + 1} of $SAVE_ATTEMPTS" }
            }
            delay(SAVE_WAIT)
        }
        throw TokenNotSavedException("The agent was registered, but its token could not be stored. Try again later and choose another name")
    }

    private suspend fun forgetOldUniverse(nextReset: Instant) {
        if (nextReset == knownReset) return
        prices.forgetBefore(Instant.now())
        atlas.clear()
        knownReset = nextReset
    }

    suspend fun fetchNextReset(): Instant =
        OffsetDateTime
            .parse(
                globalApi
                    .getStatus()
                    .awaitSingle()
                    .serverResets.next,
            ).toInstant()
}
