package com.anjo.spacetradersservice.exception

import org.springframework.web.reactive.function.client.WebClientResponseException
import tools.jackson.core.JacksonException
import tools.jackson.databind.ObjectMapper

data class GameError(
    val message: String,
    val code: Int?,
)

fun parseGameError(
    response: WebClientResponseException,
    objectMapper: ObjectMapper,
): GameError {
    val error =
        try {
            objectMapper.readTree(response.responseBodyAsString)?.path("error")
        } catch (_: JacksonException) {
            null
        }
    return GameError(
        message = error?.path("message")?.takeIf { it.isString }?.stringValue() ?: response.message,
        code = error?.path("code")?.takeIf { it.isInt }?.intValue(),
    )
}
