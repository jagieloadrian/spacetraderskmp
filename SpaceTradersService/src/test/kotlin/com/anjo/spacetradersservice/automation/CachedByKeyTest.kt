package com.anjo.spacetradersservice.automation

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.hours

class CachedByKeyTest {
    private val cache = CachedByKey<String>(1.hours)

    @Test
    fun `should load once when the value is asked for twice`() =
        runTest {
            // given
            var loads = 0

            // when
            repeat(2) { cache.get("key") { "value ${++loads}" } shouldBe "value 1" }

            // then
            cache.size shouldBe 1
        }

    @Test
    fun `should keep nothing when the load fails`() =
        runTest {
            // when
            shouldThrow<IllegalStateException> { cache.get("unknown") { error("not found") } }

            // then
            cache.size shouldBe 0
        }

    @Test
    fun `should keep nothing when the load is cancelled`() =
        runTest {
            // given
            val loading = launch { cache.get("slow") { awaitCancellation() } }
            testScheduler.runCurrent()

            // when
            loading.cancel()
            loading.join()

            // then
            cache.size shouldBe 0
        }
}
