package com.anjo.spacetraders.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.anjo.spacetraders.Samples
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class CountdownTest {
    @Test
    fun `should show days and time when the reset is far away`() {
        // when & then
        formatRemaining(4.days + 3.hours + 2.minutes + 1.seconds) shouldBe "4 days 03:02:01"
        formatRemaining(1.days) shouldBe "1 day 00:00:00"
        formatRemaining(59.seconds) shouldBe "00:00:59"
    }

    @Test
    fun `should show zero when the reset has passed`() {
        // when & then
        formatRemaining(Duration.ZERO - 5.seconds) shouldBe "00:00:00"
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun `should count again when a new time follows one that has passed`() =
        runDesktopComposeUiTest(100, 100) {
            // given
            var until by mutableStateOf(Samples.clock.now() - 1.hours)
            var remaining = Duration.INFINITE
            setContent { remaining = rememberRemaining(until, Samples.clock) }
            waitForIdle()

            // when
            until = Samples.clock.now() + 1.hours
            mainClock.autoAdvance = false
            repeat(3) { mainClock.advanceTimeByFrame() }

            // then
            remaining shouldBe 1.hours
        }
}
