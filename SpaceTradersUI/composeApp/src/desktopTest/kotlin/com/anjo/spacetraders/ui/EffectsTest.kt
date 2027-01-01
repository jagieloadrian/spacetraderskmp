package com.anjo.spacetraders.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlin.test.Test

private val SIZE = Size(200f, 100f)

class EffectsTest {
    @Test
    fun `should put the chosen place in the middle when the camera flies to it`() {
        val view = MapView.on(Offset(110f, 55f), 2f, SIZE)

        // when & then
        view.place(Offset(110f, 55f), SIZE) shouldBe Offset(100f, 50f)
    }

    @Test
    fun `should keep the edge of the map outside the window when a place lies in the corner`() {
        val view = MapView.on(Offset(0f, 0f), 2f, SIZE)

        // when & then
        view.place(Offset.Zero, SIZE) shouldBe Offset.Zero
    }

    @Test
    fun `should keep the point under the cursor when the wheel zooms`() {
        // given
        val cursor = Offset(60f, 40f)

        // when
        val view = MapView().zoomedAt(cursor, 2f, SIZE)

        // then
        view.place(cursor, SIZE) shouldBe cursor
    }

    @Test
    fun `should show the whole map when the wheel zooms out too far`() {
        val view = MapView.on(Offset(20f, 20f), 2f, SIZE).zoomedAt(Offset(10f, 10f), 0.1f, SIZE)

        // when & then
        view.zoom shouldBe 1f
        view.place(Offset(20f, 20f), SIZE) shouldBe Offset(20f, 20f)
    }

    @Test
    fun `should count to the new amount when credits change`() {
        // when & then
        between(100, 200, 0.5f) shouldBe 150
        between(1_000_000_007, 1_000_000_000, 1f) shouldBe 1_000_000_000
    }

    @Test
    fun `should choose a model of the ship when the game names its frame or type`() {
        // when & then
        Spacecraft.of("FRAME_HEAVY_FREIGHTER") shouldBe Spacecraft.FREIGHTER
        Spacecraft.of("SHIP_MINING_DRONE") shouldBe Spacecraft.DRONE
        Spacecraft.of("FRAME_FRIGATE") shouldBe Spacecraft.FRIGATE
        Spacecraft.of("FRAME_UNKNOWN") shouldBe Spacecraft.FRIGATE
        Spacecraft.entries.forEach { it.faces.shouldNotBeEmpty() }
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun `should show the section and move the scene when the animations are on`() {
        chooseEffects(true)
        runDesktopComposeUiTest(300, 300) {
            mainClock.autoAdvance = false
            var time = 0f
            setContent {
                SpaceTradersTheme {
                    SpaceBackdrop {
                        time = LocalTime.current.floatValue
                        Section("Cargo") { Note("The hold is empty") }
                    }
                }
            }

            // when
            repeat(40) { mainClock.advanceTimeByFrame() }

            // then
            onNodeWithText("The hold is empty").assertIsDisplayed()
            time shouldBeGreaterThan 0.4f
        }
    }
}
