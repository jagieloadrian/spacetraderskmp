package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.Samples
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours

class HomeViewModelTest {
    @Test
    fun `should leave out an offer when it can no longer be accepted`() {
        // given
        val late = Samples.offeredContract.copy(deadlineToAccept = Samples.now - 1.hours)

        // when & then
        currentContract(listOf(late), Samples.now) shouldBe null
        currentContract(listOf(Samples.offeredContract), Samples.now) shouldBe Samples.offeredContract
        currentContract(listOf(late.copy(accepted = true)), Samples.now)?.accepted shouldBe true
    }
}
