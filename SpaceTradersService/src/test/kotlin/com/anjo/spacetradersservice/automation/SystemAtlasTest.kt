package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.apis.SystemsApi
import com.anjo.spacetradersservice.generated.models.JumpGate
import com.anjo.spacetradersservice.generated.models.JumpGateResponse
import com.anjo.spacetradersservice.generated.models.Meta
import com.anjo.spacetradersservice.generated.models.SystemWaypointsResponse
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import reactor.core.publisher.Mono
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SystemAtlasTest {
    private val api = mockk<SystemsApi>()
    private val atlas = SystemAtlas(api)

    init {
        val page = SystemWaypointsResponse(GameSamples.neighbour.waypoints, Meta(2, 1, 20))
        every { api.getSystemWaypoints("X1-U", any(), any()) } returns Mono.just(page)
        every { api.getSystemWaypoints("X1-T", any(), any()) } returns Mono.never()
    }

    @Test
    fun `should answer for one system when another one is still loading`() =
        runTest(timeout = 5.seconds) {
            // given
            val slow = launch { atlas.map("X1-T") }
            runCurrent()

            // when
            val result = atlas.map("X1-U")

            // then
            result.waypoints shouldHaveSize 2
            slow.cancel()
        }

    @Test
    fun `should load a system again when it was forgotten`() =
        runTest {
            // given
            repeat(2) { atlas.map("X1-U") }
            verify(exactly = 1) { api.getSystemWaypoints("X1-U", any(), any()) }

            // when
            atlas.forget("X1-U")
            atlas.map("X1-U")
            atlas.clear()
            atlas.map("X1-U")

            // then
            verify(exactly = 3) { api.getSystemWaypoints("X1-U", any(), any()) }
        }

    @Test
    fun `should ask for the connections of a gate once when several steps need them`() =
        runTest {
            // given
            every { api.getJumpGate("X1-T", GATE) } returns Mono.just(JumpGateResponse(JumpGate(GATE, listOf(OTHER_GATE))))

            // when
            repeat(3) { atlas.connections(GATE) shouldContainExactly listOf(OTHER_GATE) }

            // then
            verify(exactly = 1) { api.getJumpGate("X1-T", GATE) }
        }
}
