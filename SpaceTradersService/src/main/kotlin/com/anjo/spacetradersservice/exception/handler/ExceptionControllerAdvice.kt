package com.anjo.spacetradersservice.exception.handler

import com.anjo.spacetradersservice.exception.AgentAlreadyRegisteredException
import com.anjo.spacetradersservice.exception.GameResetException
import com.anjo.spacetradersservice.exception.MissingAccountTokenException
import com.anjo.spacetradersservice.exception.NoActiveAgentException
import com.anjo.spacetradersservice.exception.NonValidActionException
import com.anjo.spacetradersservice.exception.SpaceTraderException
import com.anjo.spacetradersservice.exception.TokenNotSavedException
import com.anjo.spacetradersservice.exception.UnreadableTokenException
import com.anjo.spacetradersservice.exception.gameMessageOf
import com.anjo.spacetradersservice.model.dto.ErrorBody
import io.github.oshai.kotlinlogging.KotlinLogging
import io.netty.handler.timeout.ReadTimeoutException
import kotlinx.coroutines.CancellationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.bind.support.WebExchangeBindException
import org.springframework.web.reactive.function.client.WebClientRequestException
import org.springframework.web.reactive.function.client.WebClientResponseException
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper

private val logger = KotlinLogging.logger {}

@RestControllerAdvice
class ExceptionControllerAdvice(
    private val objectMapper: ObjectMapper,
) {
    @ExceptionHandler(SpaceTraderException::class)
    suspend fun handleRefusal(refusal: SpaceTraderException): ResponseEntity<ErrorBody> {
        val status =
            when (refusal) {
                is NonValidActionException -> HttpStatus.BAD_REQUEST
                is NoActiveAgentException -> HttpStatus.NOT_FOUND
                is AgentAlreadyRegisteredException -> HttpStatus.CONFLICT
                is GameResetException, is MissingAccountTokenException -> HttpStatus.SERVICE_UNAVAILABLE
                is TokenNotSavedException, is UnreadableTokenException -> HttpStatus.INTERNAL_SERVER_ERROR
            }
        return answer(status, refusal.message.orEmpty())
    }

    @ExceptionHandler(WebClientRequestException::class)
    suspend fun handleGameUnavailable(failure: WebClientRequestException): ResponseEntity<ErrorBody> =
        answer(
            if (failure.cause is ReadTimeoutException) HttpStatus.GATEWAY_TIMEOUT else HttpStatus.BAD_GATEWAY,
            "The game API is not available",
        )

    @ExceptionHandler(WebClientResponseException::class)
    suspend fun handleGameError(response: WebClientResponseException): ResponseEntity<ErrorBody> {
        if (!response.statusCode.isError) return answer(HttpStatus.BAD_GATEWAY, "The game API is not available")
        val status = if (response.statusCode == HttpStatus.UNAUTHORIZED) HttpStatus.BAD_GATEWAY else response.statusCode
        return answer(status, gameMessageOf(response, objectMapper))
    }

    @ExceptionHandler(WebExchangeBindException::class)
    suspend fun handleInvalidInput(invalid: WebExchangeBindException): ResponseEntity<ErrorBody> =
        answer(HttpStatus.BAD_REQUEST, "The request is not valid", invalid.fieldErrors.map { "${it.field} ${it.defaultMessage}" })

    @ExceptionHandler(ResponseStatusException::class)
    suspend fun handleUnknownRequest(failure: ResponseStatusException): ResponseEntity<ErrorBody> =
        answer(
            failure.statusCode,
            when (failure.statusCode) {
                HttpStatus.NOT_FOUND -> "This address does not exist"
                HttpStatus.BAD_REQUEST -> "The request is not valid"
                else -> "The request is not supported"
            },
        )

    @ExceptionHandler(OptimisticLockingFailureException::class, DataIntegrityViolationException::class)
    suspend fun handleConflict(): ResponseEntity<ErrorBody> = answer(HttpStatus.CONFLICT, "Something else changed the data, try again")

    @ExceptionHandler(Exception::class)
    suspend fun handleUnexpected(failure: Exception): ResponseEntity<ErrorBody> {
        if (failure is CancellationException) throw failure
        logger.error(failure) { "The request failed" }
        return answer(HttpStatus.INTERNAL_SERVER_ERROR, "The service failed to handle the request")
    }

    private fun answer(
        status: HttpStatusCode,
        message: String,
        details: List<String> = emptyList(),
    ): ResponseEntity<ErrorBody> = ResponseEntity.status(status).body(ErrorBody(titleOf(status), message, details))
}

fun titleOf(status: HttpStatusCode): String = HttpStatus.resolve(status.value())?.reasonPhrase ?: "Error ${status.value()}"
