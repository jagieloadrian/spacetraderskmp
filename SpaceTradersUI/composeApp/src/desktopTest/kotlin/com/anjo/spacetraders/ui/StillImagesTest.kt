package com.anjo.spacetraders.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import io.kotest.matchers.shouldBe
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class StillImagesTest {
    private var drawn = 0
    private val images = StillImages(maxPixels = 20_000)

    private fun draw(
        key: Int,
        side: Int,
    ) = images.getOrDraw(key) { ImageBitmap(side, side).also { drawn++ } }

    @Test
    fun `should draw every body once when a system has many small ones`() =
        runDesktopComposeUiTest {
            // when
            repeat(3) { (1..200).forEach { draw(it, side = 10) } }

            // then
            drawn shouldBe 200
        }

    @Test
    fun `should forget the old images when the memory is used up`() =
        runDesktopComposeUiTest {
            // given
            draw(1, side = 100)
            draw(2, side = 100)
            draw(3, side = 100)

            // when
            draw(1, side = 100)

            // then
            drawn shouldBe 4
        }
}
