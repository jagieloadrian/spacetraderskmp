package com.anjo.spacetradersservice.configuration

import com.anjo.spacetradersservice.exception.handler.titleOf
import com.anjo.spacetradersservice.model.dto.ErrorBody
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono
import tools.jackson.databind.ObjectMapper

@Component
class ErrorWriter(
    private val objectMapper: ObjectMapper,
) {
    fun write(
        exchange: ServerWebExchange,
        status: HttpStatus,
        message: String,
    ): Mono<Void> {
        val response = exchange.response
        response.statusCode = status
        response.headers.contentType = MediaType.APPLICATION_JSON
        val body = objectMapper.writeValueAsBytes(ErrorBody(titleOf(status), message))
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)))
    }
}
