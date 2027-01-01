package com.anjo.spacetraders.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import io.kotest.matchers.collections.shouldBeEmpty
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ComponentsTest {
    @Test
    fun `should tell how to fix the symbol when a part is missing`() =
        runDesktopComposeUiTest {
            // given
            val confirmed = mutableListOf<String>()
            setContent { SpaceTradersTheme { SymbolDialog("Warp", "Waypoint", "Start warp", confirmed::add) {} } }

            // when
            onNodeWithText("Waypoint").performTextInput("X1-UA6")
            onNodeWithText("Start warp").performClick()

            // then
            onNodeWithText("Use three parts with hyphens, for example X1-UA6-AB1C").assertExists()
            confirmed.shouldBeEmpty()
        }
}
