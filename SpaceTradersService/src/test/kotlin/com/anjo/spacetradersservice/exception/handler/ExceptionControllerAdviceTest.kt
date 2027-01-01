package com.anjo.spacetradersservice.exception.handler

import com.anjo.spacetradersservice.model.dto.ErrorBody
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.netty.handler.timeout.ReadTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.web.reactive.function.client.WebClientRequestException
import org.springframework.web.reactive.function.client.WebClientResponseException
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

    @Test
    fun `should hide the reason when the failure is unexpected`() =
        runTest {
            // when
            val response = advice.handleUnexpected(IllegalStateException("password in the database"))

            // then
            response.statusCode shouldBe HttpStatus.INTERNAL_SERVER_ERROR
            response.body shouldBe ErrorBody("Internal Server Error", "The service failed to handle the request")
        }

    @Test
    fun `should pass the cancellation on when the client is gone`() =
        runTest {
            // when & then
            shouldThrow<CancellationException> { advice.handleUnexpected(CancellationException("gone")) }
        }

    @Test
    fun `should return 502 when the answer of the game breaks off`() =
        runTest {
            // given
            val broken = WebClientResponseException.create(200, "OK", HttpHeaders(), ByteArray(0), null)

            // when & then
            advice.handleGameError(broken).statusCode shouldBe HttpStatus.BAD_GATEWAY
        }

    private fun requestException(cause: Throwable) = WebClientRequestException(cause, HttpMethod.GET, URI("http://game"), HttpHeaders())
}
