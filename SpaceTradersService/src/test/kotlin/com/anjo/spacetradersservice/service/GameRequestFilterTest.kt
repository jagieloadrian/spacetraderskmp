package com.anjo.spacetradersservice.service

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatus.BAD_GATEWAY
import org.springframework.http.HttpStatus.OK
import org.springframework.http.HttpStatus.TOO_MANY_REQUESTS
import org.springframework.web.reactive.function.client.ClientRequest
import org.springframework.web.reactive.function.client.ClientResponse
import org.springframework.web.reactive.function.client.ExchangeFunction
import reactor.core.publisher.Mono
import java.net.URI
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameRequestFilterTest {

    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private var calls = 0

    @Test
    fun `should wait for the limit reset when the game returns 429`() = runTest {
        // when
        val result = send(HttpMethod.POST, response(TOO_MANY_REQUESTS, "2026-01-01T00:00:07Z"), response(OK))

        // then
        result.statusCode() shouldBe OK
        calls shouldBe 2
        currentTime shouldBe 7000L
    }

    @Test
    fun `should back off when the reset header is not a date`() = runTest {
        // when
        val result = send(HttpMethod.GET, response(TOO_MANY_REQUESTS, "soon"), response(OK))

        // then
        result.statusCode() shouldBe OK
        currentTime shouldBe 1000L
    }

    @Test
    fun `should return the last response when every attempt fails`() = runTest {
        // when
        val result = send(HttpMethod.GET, response(BAD_GATEWAY))

        // then
        result.statusCode() shouldBe BAD_GATEWAY
        calls shouldBe 4
        currentTime shouldBe 7000L
    }

    @Test
    fun `should not repeat an action when the game returns 502`() = runTest {
        // when
        val result = send(HttpMethod.POST, response(BAD_GATEWAY), response(OK))

        // then
        result.statusCode() shouldBe BAD_GATEWAY
        calls shouldBe 1
    }

    private suspend fun TestScope.send(method: HttpMethod, vararg responses: ClientResponse): ClientResponse {
        val filter = GameRequestFilter(GameRateLimiter(requestsPerSecond = 2, testTimeSource), Clock.fixed(now, ZoneOffset.UTC))
        val next = ExchangeFunction { Mono.just(responses[minOf(calls++, responses.lastIndex)]) }
        return filter.exchange(ClientRequest.create(method, URI("http://game")).build(), next)
    }

    private fun response(status: HttpStatus, reset: String? = null): ClientResponse =
        ClientResponse.create(status).apply { reset?.let { header("x-ratelimit-reset", it) } }.build()
}
