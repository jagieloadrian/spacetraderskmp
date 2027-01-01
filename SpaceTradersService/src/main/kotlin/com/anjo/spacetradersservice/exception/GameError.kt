package com.anjo.spacetradersservice.exception

import org.springframework.web.reactive.function.client.WebClientResponseException
import tools.jackson.core.JacksonException
import tools.jackson.databind.ObjectMapper

fun gameMessageOf(
    response: WebClientResponseException,
    objectMapper: ObjectMapper,
): String {
    val error =
        try {
            objectMapper.readTree(response.responseBodyAsString)?.path("error")
        } catch (_: JacksonException) {
            null
        }
    return error?.path("message")?.takeIf { it.isString }?.stringValue() ?: response.message
}
