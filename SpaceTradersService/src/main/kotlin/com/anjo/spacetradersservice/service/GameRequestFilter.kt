package com.anjo.spacetradersservice.service

import kotlinx.coroutines.delay
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.reactor.awaitSingleOrNull
import kotlinx.coroutines.reactor.mono
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.web.reactive.function.client.ClientRequest
import org.springframework.web.reactive.function.client.ClientResponse
import org.springframework.web.reactive.function.client.ExchangeFilterFunction
import org.springframework.web.reactive.function.client.ExchangeFunction
import reactor.core.publisher.Mono
import java.time.Clock
import java.time.Duration
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

private const val RATE_LIMIT_RESET_HEADER = "x-ratelimit-reset"
private const val MAX_RETRIES = 3
private val MAX_WAIT = Duration.ofSeconds(60)

class GameRequestFilter(
    private val rateLimiter: GameRateLimiter,
    private val clock: Clock,
) : ExchangeFilterFunction {

    override fun filter(request: ClientRequest, next: ExchangeFunction): Mono<ClientResponse> =
        mono { exchange(request, next) }

    suspend fun exchange(request: ClientRequest, next: ExchangeFunction): ClientResponse {
        repeat(MAX_RETRIES) { attempt ->
            val response = send(request, next)
            if (!isRetryable(request, response)) return response
            response.releaseBody().awaitSingleOrNull()
            delay(waitTime(response, attempt).toMillis())
        }
        return send(request, next)
    }

    private suspend fun send(request: ClientRequest, next: ExchangeFunction): ClientResponse {
        rateLimiter.acquire()
        return next.exchange(request).awaitSingle()
    }

    private fun isRetryable(request: ClientRequest, response: ClientResponse): Boolean =
        when (response.statusCode()) {
            HttpStatus.TOO_MANY_REQUESTS -> true
            HttpStatus.BAD_GATEWAY -> request.method() == HttpMethod.GET
            else -> false
        }

    private fun waitTime(response: ClientResponse, attempt: Int): Duration {
        val backoff = Duration.ofSeconds(1L shl attempt)
        val untilReset = response.headers().header(RATE_LIMIT_RESET_HEADER).firstOrNull()?.let(::timeUntil)
        return maxOf(backoff, untilReset ?: Duration.ZERO).coerceAtMost(MAX_WAIT)
    }

    private fun timeUntil(timestamp: String): Duration? =
        try {
            Duration.between(clock.instant(), OffsetDateTime.parse(timestamp))
        } catch (_: DateTimeParseException) {
            null
        }
}
