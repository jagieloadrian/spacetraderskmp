package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.api.AccountTokenState
import com.anjo.spacetraders.on
import com.anjo.spacetraders.pageOf
import com.anjo.spacetraders.ui.Loadable
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours

class HomeViewModelTest : ViewModelTest() {
    @Test
    fun `should leave out an offer when it can no longer be accepted`() {
        // given
        val late = Samples.offeredContract.copy(deadlineToAccept = Samples.now - 1.hours)

        // when & then
        currentContract(listOf(late), Samples.now) shouldBe null
        currentContract(listOf(Samples.offeredContract), Samples.now) shouldBe Samples.offeredContract
        currentContract(listOf(late.copy(accepted = true)), Samples.now)?.accepted shouldBe true
    }

    @Test
    fun `should offer a registration when the agent disappears in a reset`() =
        runTest {
            // given
            val model = HomeViewModel(backend.services().api)
            model.refresh()
            model.player.await { it is Loadable.Ready }
            backend
                .fail("GET /api/agents/me", 404, "You have no agent")
                .on("GET /api/account-token", AccountTokenState(configured = true, editable = false))
                .on("GET /api/factions", pageOf(*Samples.factions.toTypedArray()))

            // when
            model.follow(null)

            // then
            model.player.await { it is Loadable.Ready && it.value is Player.Unregistered }
        }
}
