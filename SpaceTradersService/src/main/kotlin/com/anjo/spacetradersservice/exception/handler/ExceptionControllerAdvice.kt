package com.anjo.spacetradersservice.exception.handler

import com.anjo.spacetradersservice.exception.AgentAlreadyRegisteredException
import com.anjo.spacetradersservice.exception.MissingAccountTokenException
import com.anjo.spacetradersservice.exception.NoActiveAgentException
import com.anjo.spacetradersservice.exception.NonSpaceTraderValidException
import com.anjo.spacetradersservice.exception.NonValidActionException
import com.anjo.spacetradersservice.exception.TokenNotSavedException
import com.anjo.spacetradersservice.exception.parseGameError
import io.netty.handler.timeout.ReadTimeoutException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.reactive.function.client.WebClientRequestException
import org.springframework.web.reactive.function.client.WebClientResponseException
import tools.jackson.databind.ObjectMapper

@ControllerAdvice
class ExceptionControllerAdvice(
    private val objectMapper: ObjectMapper,
) {
    @ExceptionHandler(NonSpaceTraderValidException::class)
    suspend fun handleNonValidException(nonValidExc: NonSpaceTraderValidException): ResponseEntity<ErrorMessageModel> {
        val errorResponse = ErrorMessageModel(nonValidExc.message ?: "", HttpStatus.BAD_REQUEST.value())
        return ResponseEntity(errorResponse, HttpStatus.BAD_REQUEST)
    }

    @ExceptionHandler(NonValidActionException::class)
    suspend fun handleNonValidActionException(nonValidExc: NonValidActionException): ResponseEntity<ErrorMessageModel> {
        val errorResponse = ErrorMessageModel(nonValidExc.message ?: "", HttpStatus.BAD_REQUEST.value())
        return ResponseEntity(errorResponse, HttpStatus.BAD_REQUEST)
    }

    @ExceptionHandler(NoActiveAgentException::class)
    suspend fun handleNoActiveAgent(notFoundExc: NoActiveAgentException): ResponseEntity<ErrorMessageModel> {
        val errorResponse = ErrorMessageModel(notFoundExc.message ?: "", HttpStatus.NOT_FOUND.value())
        return ResponseEntity(errorResponse, HttpStatus.NOT_FOUND)
    }

    @ExceptionHandler(MissingAccountTokenException::class)
    suspend fun handleMissingAccountToken(missingToken: MissingAccountTokenException): ResponseEntity<ErrorMessageModel> {
        val errorResponse = ErrorMessageModel(missingToken.message ?: "", HttpStatus.SERVICE_UNAVAILABLE.value())
        return ResponseEntity(errorResponse, HttpStatus.SERVICE_UNAVAILABLE)
    }

    @ExceptionHandler(AgentAlreadyRegisteredException::class)
    suspend fun handleAlreadyRegistered(registeredExc: AgentAlreadyRegisteredException): ResponseEntity<ErrorMessageModel> {
        val errorResponse = ErrorMessageModel(registeredExc.message ?: "", HttpStatus.CONFLICT.value())
        return ResponseEntity(errorResponse, HttpStatus.CONFLICT)
    }

    @ExceptionHandler(TokenNotSavedException::class)
    suspend fun handleTokenNotSaved(notSaved: TokenNotSavedException): ResponseEntity<ErrorMessageModel> {
        val errorResponse = ErrorMessageModel(notSaved.message ?: "", HttpStatus.INTERNAL_SERVER_ERROR.value())
        return ResponseEntity(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR)
    }

    @ExceptionHandler(WebClientRequestException::class)
    suspend fun handleGameUnavailable(requestExc: WebClientRequestException): ResponseEntity<ErrorMessageModel> {
        val status = if (requestExc.cause is ReadTimeoutException) HttpStatus.GATEWAY_TIMEOUT else HttpStatus.BAD_GATEWAY
        return ResponseEntity(ErrorMessageModel("The game API is not available", status.value()), status)
    }

    @ExceptionHandler(WebClientResponseException::class)
    suspend fun handleGameError(gameExc: WebClientResponseException): ResponseEntity<ErrorMessageModel> {
        val error = parseGameError(gameExc, objectMapper)
        val status = if (gameExc.statusCode == HttpStatus.UNAUTHORIZED) HttpStatus.BAD_GATEWAY else gameExc.statusCode
        val errorResponse =
            ErrorMessageModel(
                errorMessage = error.message,
                httpStatusCode = status.value(),
                gameErrorCode = error.code,
            )
        return ResponseEntity(errorResponse, status)
    }
}

data class ErrorMessageModel(
    val errorMessage: String,
    val httpStatusCode: Int,
    val gameErrorCode: Int? = null,
)
