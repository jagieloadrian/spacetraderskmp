package com.anjo.spacetradersservice.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameRateLimiterTest {
    @Test
    fun `should allow two requests per second when the burst is used up`() =
        runTest {
            // given
            val limiter = GameRateLimiter(requestsPerSecond = 2, testTimeSource)

            // when
            val result =
                List(36) {
                    limiter.acquire()
                    currentTime
                }

            // then
            result.take(32).all { it == 0L } shouldBe true
            result.drop(32) shouldContainExactly listOf(1000L, 1000L, 2000L, 2000L)
        }

    @Test
    fun `should share one limit when callers are concurrent`() =
        runTest {
            // given
            val limiter = GameRateLimiter(requestsPerSecond = 2, testTimeSource)

            // when
            List(34) { async { limiter.acquire() } }.awaitAll()

            // then
            currentTime shouldBe 1000L
        }

    @Test
    fun `should refuse the limit when it allows no request`() {
        // when & then
        shouldThrow<IllegalArgumentException> { GameRateLimiter(requestsPerSecond = 0) }
    }
}
