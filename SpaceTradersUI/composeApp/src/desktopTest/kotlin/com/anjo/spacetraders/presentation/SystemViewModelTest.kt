package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.on
import com.anjo.spacetraders.pageOf
import com.anjo.spacetraders.ui.Loadable
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class SystemViewModelTest : ViewModelTest() {
    private val model = SystemViewModel(backend.services().api, "X1-UA6")

    init {
        backend
            .on("GET /api/solar-system/X1-UA6", Samples.system)
            .on("GET /api/solar-system/X1-UA6/waypoints", pageOf(Samples.waypoint))
    }

    @Test
    fun `should keep the ships when the repeated check fails`() =
        runTest {
            // given
            model.refresh().join()
            backend.fail("GET /api/fleet", 503, "The game does not answer")

            // when
            model.poll().join()

            // then
            (model.state.value as Loadable.Ready).value.fleet.size shouldBe 1
        }

    @Test
    fun `should read the places again when the player reloads the map`() =
        runTest {
            // given
            model.refresh().join()
            backend.on("GET /api/solar-system/X1-UA6/waypoints", pageOf(Samples.waypoint, Samples.waypoint.copy(symbol = "X1-UA6-NEW")))

            // when
            model.reload().join()

            // then
            (model.state.value as Loadable.Ready).value.waypoints.size shouldBe 2
        }

    @Test
    fun `should show the map when the player has no agent`() =
        runTest {
            // given
            backend.fail("GET /api/fleet", 404, "You have no agent")

            // when
            model.refresh().join()

            // then
            (model.state.value as Loadable.Ready).value.fleet.size shouldBe 0
        }
}
