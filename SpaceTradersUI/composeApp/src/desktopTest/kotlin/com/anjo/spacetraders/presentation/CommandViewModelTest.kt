package com.anjo.spacetraders.presentation

import androidx.lifecycle.viewModelScope
import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.on
import com.anjo.spacetraders.pageOf
import com.anjo.spacetraders.ui.Loadable
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

class CommandViewModelTest : ViewModelTest() {
    private var now = Samples.now
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val model by lazy { CommandViewModel(backend.services().api, clock) }

    @AfterTest
    fun stopPolling() = model.viewModelScope.cancel()

    @Test
    fun `should count the earnings from zero when another agent plays`() =
        runTest {
            // given
            model.command.await { it != null }
            backend.on("GET /api/agents/me", Samples.agent.copy(symbol = "PHOENIX", credits = 200_000))

            // when
            model.reload()

            // then
            model.command.await { it?.agent?.symbol == "PHOENIX" }?.earned shouldBe 0
        }

    @Test
    fun `should tell the reason when the summary cannot be refreshed`() =
        runTest {
            // given
            backend.fail("GET /api/fleet", 503, "The game does not answer")

            // when
            model.reload()

            // then
            model.messages.await() shouldBe "The game does not answer"
        }

    @Test
    fun `should hide the summary when the agent is gone`() =
        runTest {
            // given
            model.command.await { it?.places != null }
            backend.fail("GET /api/agents/me", 404, "You have no agent")

            // when
            model.reload()

            // then
            model.command.await { it == null } shouldBe null
        }

    @Test
    fun `should read the markets again when they are old`() =
        runTest {
            // given
            model.command.await { it?.places == Samples.places }
            backend.on("GET /api/market/places/X1-UA6", Samples.places.take(1))

            // when
            now += 30.minutes
            model.reload()

            // then
            model.command.await { it?.places?.size == 1 }?.places shouldBe Samples.places.take(1)
        }
}
