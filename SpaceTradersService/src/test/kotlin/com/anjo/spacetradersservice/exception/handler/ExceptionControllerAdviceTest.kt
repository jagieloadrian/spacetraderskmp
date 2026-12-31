package com.anjo.spacetradersservice.exception.handler

import io.kotest.matchers.shouldBe
import io.netty.handler.timeout.ReadTimeoutException
import kotlinx.coroutines.test.runTest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.web.reactive.function.client.WebClientRequestException
import tools.jackson.databind.ObjectMapper
import java.net.ConnectException
import java.net.URI
import kotlin.test.Test

class ExceptionControllerAdviceTest {
    private val advice = ExceptionControllerAdvice(ObjectMapper())

    @Test
    fun `should return 504 when the game does not respond in time`() =
        runTest {
            // when & then
            advice.handleGameUnavailable(requestException(ReadTimeoutException.INSTANCE)).statusCode shouldBe HttpStatus.GATEWAY_TIMEOUT
        }

    @Test
    fun `should return 502 when the connection to the game fails`() =
        runTest {
            // when & then
            advice.handleGameUnavailable(requestException(ConnectException())).statusCode shouldBe HttpStatus.BAD_GATEWAY
        }

    private fun requestException(cause: Throwable) = WebClientRequestException(cause, HttpMethod.GET, URI("http://game"), HttpHeaders())
}
