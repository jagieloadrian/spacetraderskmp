package com.anjo.spacetraders.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import kotlin.test.Test

class ColorsTest {
    @Test
    fun `should separate the tonal buttons from the panels when they stand in a group`() {
        // given
        val button = RetroColors.secondaryContainer
        val panels = listOf(RetroColors.surface, RetroColors.surfaceContainer, RetroColors.surfaceContainerHighest)

        // when & then
        panels.forEach { contrast(button, it) shouldBeGreaterThanOrEqual 3f }
        contrast(button, RetroColors.onSecondaryContainer) shouldBeGreaterThanOrEqual 4.5f
    }

    private fun contrast(
        one: Color,
        other: Color,
    ): Float {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
