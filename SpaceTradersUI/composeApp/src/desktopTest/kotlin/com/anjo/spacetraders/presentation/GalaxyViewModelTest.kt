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
            sent("GET /api/solar-system") shouldBe pages + 1
        }

    @Test
    fun `should show the new stars when the universe was reset`() =
        runTest {
            // given
            model.refresh()
            model.state.await { it is Loadable.Ready }
            backend.on("GET /api/solar-system", pageOf(Samples.system.copy(symbol = "X1-NEW")))

            // when
            model.refresh()

            // then
            val galaxy = model.state.await { it is Loadable.Ready && it.value.total == 1 } as Loadable.Ready
            galaxy.value.systems.map { it.symbol } shouldBe listOf("X1-NEW")
        }

    @Test
    fun `should keep the ships on the map when they cannot be read`() =
        runTest {
            // given
            model.refresh()
            model.state.await { it is Loadable.Ready }
            backend.fail("GET /api/fleet", 503, "The game does not answer")

            // when
            model.refresh().join()

            // then
            (model.state.value as Loadable.Ready).value.ships.size shouldBe 1
        }
}
