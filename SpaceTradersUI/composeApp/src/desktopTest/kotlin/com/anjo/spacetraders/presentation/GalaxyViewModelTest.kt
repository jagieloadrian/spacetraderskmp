package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.on
import com.anjo.spacetraders.pageOf
import com.anjo.spacetraders.ui.Loadable
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class GalaxyViewModelTest : ViewModelTest() {
    private val model = GalaxyViewModel(backend.services().api)

    @Test
    fun `should keep the loaded stars when the galaxy is refreshed`() =
        runTest {
            // given
            model.refresh()
            model.state.await { it is Loadable.Ready }
            val pages = sent("GET /api/solar-system")
            backend.on("GET /api/fleet", pageOf(Samples.ship, Samples.flyingShip))

            // when
            model.refresh()

            // then
            model.state.await { it is Loadable.Ready && it.value.ships.size == 2 }
            sent("GET /api/solar-system") shouldBe pages
        }
}
