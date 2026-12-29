package com.anjo.spacetraders.ui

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
        formatRemaining(4.days + 3.hours + 2.minutes + 1.seconds) shouldBe "4 days 03:02:01"
        formatRemaining(1.days) shouldBe "1 day 00:00:00"
        formatRemaining(59.seconds) shouldBe "00:00:59"
    }

    @Test
    fun `should show zero when the reset has passed`() {
        formatRemaining(Duration.ZERO - 5.seconds) shouldBe "00:00:00"
    }
}
