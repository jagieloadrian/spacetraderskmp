package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.configuration.AppProperties
import com.anjo.spacetradersservice.exception.AgentAlreadyRegisteredException
import com.anjo.spacetradersservice.exception.MissingAccountTokenException
import com.anjo.spacetradersservice.exception.NonSpaceTraderValidException
import com.anjo.spacetradersservice.generated.apis.GlobalApi
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import com.anjo.spacetradersservice.model.dto.RegistrationResult
import com.anjo.spacetradersservice.model.dto.toResult
import com.anjo.spacetradersservice.utils.prepareToken
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service
import java.time.Instant
import java.time.OffsetDateTime

@Service
class RegisterService(
    private val globalApi: GlobalApi,
    private val registeredAgentService: RegisteredAgentService,
    private val properties: AppProperties,
) {
    private val registration = Mutex()

    suspend fun registerNewUser(
        request: RegisterRequest,
        ownerSub: String,
    ): RegistrationResult {
        if (properties.accountToken.isBlank()) {
            throw MissingAccountTokenException("SPACETRADERS_ACCOUNT_TOKEN is not configured")
        }
        return registration.withLock {
            if (registeredAgentService.hasActiveAgent(ownerSub)) {
                throw AgentAlreadyRegisteredException("You already have an agent in the current server reset")
            }
            val nextReset = fetchNextReset()
            if (nextReset.isBefore(Instant.now())) {
                throw NonSpaceTraderValidException("Non valid resetDate")
            }
            withContext(NonCancellable) { registerAndSave(request, ownerSub, nextReset) }
        }
    }

    private suspend fun registerAndSave(
        request: RegisterRequest,
        ownerSub: String,
        nextReset: Instant,
    ): RegistrationResult {
        val registered = globalApi.register(prepareToken(properties.accountToken), request).awaitSingle().data
        registeredAgentService.save(ownerSub, registered.agent.symbol, registered.token, nextReset)
        return registered.toResult()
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
