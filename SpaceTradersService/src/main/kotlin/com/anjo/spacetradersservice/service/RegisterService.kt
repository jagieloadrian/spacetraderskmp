package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.exception.MissingAccountTokenException
import com.anjo.spacetradersservice.exception.NonSpaceTraderValidException
import com.anjo.spacetradersservice.generated.apis.GlobalApi
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import com.anjo.spacetradersservice.generated.models.RegisterResponseData
import com.anjo.spacetradersservice.model.mapToUser
import com.anjo.spacetradersservice.repository.SpaceTraderRepository
import com.anjo.spacetradersservice.utils.prepareToken
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

@Service
class RegisterService(
        private val globalApi: GlobalApi,
        private val repository: SpaceTraderRepository,
        @Value("\${app.accountToken}") private val accountToken: String,
) {

    suspend fun registerNewUser(request: RegisterRequest): RegisterResponseData {
        if (accountToken.isBlank()) {
            throw MissingAccountTokenException("SPACETRADERS_ACCOUNT_TOKEN is not configured")
        }
        val nextResetDate = fetchNextResetDate()
        if (nextResetDate.isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
            throw NonSpaceTraderValidException("Non valid resetDate")
        }
        val registered = globalApi.register(prepareToken(accountToken), request).awaitSingle().data
        repository.save(registered.mapToUser(nextResetDate, request.email))
        return registered
    }

    private suspend fun fetchNextResetDate(): LocalDateTime =
        OffsetDateTime.parse(globalApi.getStatus().awaitSingle().serverResets.next)
                .withOffsetSameInstant(ZoneOffset.UTC)
                .toLocalDateTime()
}
