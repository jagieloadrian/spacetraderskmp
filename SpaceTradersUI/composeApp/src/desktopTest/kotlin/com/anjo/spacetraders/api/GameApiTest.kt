package com.anjo.spacetraders.api

import com.anjo.spacetraders.FakeBackend
import com.anjo.spacetraders.STATUS_JSON
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.time.Instant

class GameApiTest {
    private val backend = FakeBackend()

    @Test
    fun `should read the next reset when the status is fetched`() =
        runTest {
            // given
            val api = backend.on("GET /api/status", STATUS_JSON).services().api

            // when
            val status = api.status()

            // then
            status.serverResets.next shouldBe Instant.parse("2027-01-03T13:00:00Z")
        }

    @Test
    fun `should keep the backend message when the request fails`() =
        runTest {
            // given
            val api = backend.fail("GET /api/agents/me", 404, "You have no agent").services().api

            // when
            val error = shouldThrow<ApiException> { api.myAgent() }

            // then
            error.message shouldBe "You have no agent"
            error.status shouldBe 404
        }

    @Test
    fun `should name the wrong field when the backend refuses the input`() =
        runTest {
            // given
            val body = """{"error":"Bad Request","message":"The request is not valid","details":["email must be real"]}"""
            val api = backend.on("GET /api/agents/me", body, HttpStatusCode.BadRequest).services().api

            // when
            val error = shouldThrow<ApiException> { api.myAgent() }

            // then
            error.message shouldBe "The request is not valid: email must be real"
        }

    @Test
    fun `should read empty lists when the backend sends null`() =
        runTest {
            // given
            val body = """{"symbol":"A","exports":[],"imports":[],"exchange":[],"tradeGoods":null,"transactions":null}"""
            val api = backend.on("GET /api/solar-system/X1-A/waypoints/X1-A-1/market", body, HttpStatusCode.OK).services().api

            // when
            val market = api.market("X1-A-1")

            // then
            market.tradeGoods shouldBe emptyList()
        }

    @Test
    fun `should sign out when the backend answers 401`() =
        runTest {
            // given
            val services = backend.fail("GET /api/status", 401, "Sign in is required").services()
            services.session.signIn()

            // when
            shouldThrow<ApiException> { services.api.status() }

            // then
            services.session.signedIn.value shouldBe false
        }

    @Test
    fun `should report an unexpected response when the body is not the expected JSON`() =
        runTest {
            // given
            val api = backend.on("GET /api/status", "<html>", HttpStatusCode.OK).services().api

            // when
            val error = shouldThrow<ApiException> { api.status() }

            // then
            error.message shouldBe "The server sent an unexpected response"
        }

    @Test
    fun `should report no connection when the server is unreachable`() =
        runTest {
            // given
            val session = backend.services().session
            val http = HttpClient(MockEngine { throw IOException("refused") }) { jsonDefaults() }

            // when
            val error = shouldThrow<ApiException> { GameApi(http, "http://backend", session).status() }

            // then
            error.message shouldBe "No connection to the server"
        }
}
