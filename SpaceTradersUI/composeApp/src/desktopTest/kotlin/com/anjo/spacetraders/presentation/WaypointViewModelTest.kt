package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.on
import com.anjo.spacetraders.pageOf
import com.anjo.spacetraders.ui.Loadable
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class WaypointViewModelTest : ViewModelTest() {
    private val model = WaypointViewModel(backend.services().api, "X1-UA6-H50")

    @Test
    fun `should keep the place on the screen when the ships cannot be refreshed`() =
        runTest {
            // given
            model.refresh()
            model.state.await { it is Loadable.Ready }
            backend.fail("GET /api/automation/bots", 503, "The game does not answer")

            // when
            model.refreshShips().join()

            // then
            (model.state.value is Loadable.Ready) shouldBe true
        }

    @Test
    fun `should read the prices when the first ship arrives`() =
        runTest {
            // given
            backend.on("GET /api/fleet", pageOf<Ship>())
            model.refresh().join()
            val before = sent("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/market")
            backend.on("GET /api/fleet", pageOf(Samples.ship))

            // when
            model.refreshShips().join()

            // then
            sent("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/market") shouldBe before + 1
            (model.state.value as Loadable.Ready).value.ships.size shouldBe 1
        }

    @Test
    fun `should keep the place and tell the reason when a later refresh fails`() =
        runTest {
            // given
            model.refresh()
            model.state.await { it is Loadable.Ready }
            backend.fail("GET /api/fleet", 503, "The game does not answer")

            // when
            model.refresh()

            // then
            model.messages.await() shouldBe "The game does not answer"
            (model.state.value is Loadable.Ready) shouldBe true
        }
}
