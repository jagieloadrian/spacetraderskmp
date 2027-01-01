package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.api.JumpGate
import com.anjo.spacetraders.on
import com.anjo.spacetraders.pageOf
import com.anjo.spacetraders.ui.Loadable
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class ShipViewModelTest : ViewModelTest() {
    private val model = ShipViewModel(backend.services().api, "ORION-1", Samples.clock)

    @Test
    fun `should show the ship in orbit when the extraction fails after leaving the dock`() =
        runTest {
            // given
            model.refresh()
            model.state.await { it is Loadable.Ready }
            backend
                .on("POST /api/fleet/ORION-1/orbit", "{}")
                .fail("POST /api/fleet/ORION-1/extract-resource", 400, "The ship is on cooldown")
                .on("GET /api/fleet/ORION-1", Samples.ship)
            val before = sent("GET /api/fleet/ORION-1")

            // when
            model.extract()

            // then
            model.messages.await() shouldBe "The ship is on cooldown"
            model.state.await { it is Loadable.Ready && !it.value.ship.nav.isDocked }
            sent("GET /api/fleet/ORION-1") shouldBe before + 2
        }

    @Test
    fun `should tell that the bot is stopped when the ship cannot be scrapped`() =
        runTest {
            // given
            backend
                .on("GET /api/automation/bots", Samples.bots)
                .on("DELETE /api/automation/bots/ORION-1", "{}")
                .fail("POST /api/fleet/ORION-1/scrap", 400, "Ships are scrapped only at a shipyard")
            model.refresh()
            model.state.await { it is Loadable.Ready }

            // when
            model.scrap()

            // then
            model.messages.await() shouldContain "The bot of ORION-1 is stopped"
        }

    @Test
    fun `should stop showing the ship when it does not exist any more`() =
        runTest {
            // given
            model.refresh()
            model.state.await { it is Loadable.Ready }
            backend.fail("GET /api/fleet/ORION-1", 404, "The ship does not exist")

            // when
            model.refresh().join()

            // then
            model.state.value shouldBe Loadable.Failed("The ship does not exist")
        }

    @Test
    fun `should tell it when the gate leads nowhere`() =
        runTest {
            // given
            backend.on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/jump-gate", JumpGate(emptyList()))

            // when
            model.openJumps()

            // then
            model.messages.await() shouldBe "This gate is not connected to another system"
        }

    @Test
    fun `should show the newest answer when an older one comes later`() =
        runTest {
            // given
            model.refresh().join()

            // when
            val older = model.poll()
            val newer = model.refresh()
            newer.join()

            // then
            older.isCancelled shouldBe true
        }

    @Test
    fun `should stay quiet when the repeated check fails`() =
        runTest {
            // given
            model.refresh()
            model.state.await { it is Loadable.Ready }
            backend.fail("GET /api/fleet/ORION-1", 503, "The game does not answer")
            model.poll().join()
            backend.fail("GET /api/fleet/ORION-1", 503, "The player asked")

            // when
            model.refresh()

            // then
            model.messages.await() shouldBe "The player asked"
        }
}
