package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.automation.GameSamples.ship
import com.anjo.spacetradersservice.generated.models.ShipNavStatus
import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.service.RegisteredAgentService
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpRequest
import org.springframework.web.reactive.function.client.WebClientResponseException
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val OWNER = "owner"

class BotRunnerTest {
    private val agents = mockk<RegisteredAgentService>()
    private val operations = mockk<ShipOperations>()
    private val resets = mockk<ResetService>(relaxed = true)
    private val routine = mockk<BotRoutine>()
    private val runner by lazy { BotRunner(agents, operations, resets, JsonMapper(), listOf(routine)) }

    @BeforeEach
    fun prepareAgent() {
        every { routine.task } returns BotTask.MINING
        coEvery { agents.findActiveToken(OWNER) } returns TOKEN
        coEvery { operations.ship("SHIP-1", TOKEN) } returns ship()
        coEvery { routine.step(any(), TOKEN) } returns BotStep("done")
    }

    @Test
    fun `should wait for the arrival when the ship is in transit`() =
        runTest {
            // given
            val flying = ship(status = ShipNavStatus.IN_TRANSIT)
            val route = flying.nav.route.copy(arrival = OffsetDateTime.now().plusSeconds(90))
            coEvery { operations.ship("SHIP-1", TOKEN) } returns flying.copy(nav = flying.nav.copy(route = route))

            // when
            val step = step()

            // then
            (step.wait in 85.seconds..92.seconds) shouldBe true
            coVerify(exactly = 0) { routine.step(any(), any()) }
        }

    @Test
    fun `should wait for an agent when the server was reset`() =
        runTest {
            // given
            coEvery { agents.findActiveToken(OWNER) } returns null

            // when & then
            step().status shouldContain "Waiting for an agent"
        }

    @Test
    fun `should check for a reset when the game rejects the token`() =
        runTest {
            // given
            coEvery { operations.ship("SHIP-1", TOKEN) } throws refused(401, "/my/ships/SHIP-1")

            // when & then
            step().wait shouldBe 1.minutes
            coVerify { resets.handleRejectedToken(OWNER) }
        }

    @Test
    fun `should finish when the ship does not exist`() =
        runTest {
            // given
            coEvery { operations.ship("SHIP-1", TOKEN) } throws refused(403, "/my/ships/SHIP-1")

            // when & then
            step().finished shouldBe true
        }

    @Test
    fun `should show the reason and retry when the game refuses an action`() =
        runTest {
            // given
            coEvery { routine.step(any(), TOKEN) } throws refused(400, "/my/ships/SHIP-1/sell")

            // then
            step() shouldBe BotStep("The game refused: Not enough cargo", 1.minutes)
        }

    @Test
    fun `should keep running when the routine fails unexpectedly`() =
        runTest {
            // given
            coEvery { routine.step(any(), TOKEN) } throws IllegalStateException("bug")

            // when & then
            step() shouldBe BotStep("Stopped by an unexpected error, trying again", 5.minutes)
        }

    @Test
    fun `should keep running when the check for a reset fails`() =
        runTest {
            // given
            coEvery { operations.ship("SHIP-1", TOKEN) } throws refused(401, "/my/ships/SHIP-1")
            coEvery { resets.handleRejectedToken(OWNER) } throws IllegalStateException("database")

            // when & then
            step() shouldBe BotStep("Stopped by an unexpected error, trying again", 5.minutes)
        }

    private suspend fun step() = runner.step(OWNER, "SHIP-1", BotTask.MINING)

    private fun refused(
        status: Int,
        path: String,
    ): WebClientResponseException {
        val request = mockk<HttpRequest>()
        every { request.uri } returns URI("https://game.example.com/v2$path")
        every { request.method } returns HttpMethod.GET
        val body = """{"error":{"code":4219,"message":"Not enough cargo"}}"""
        return WebClientResponseException.create(status, "refused", HttpHeaders(), body.toByteArray(), null, request)
    }
}
