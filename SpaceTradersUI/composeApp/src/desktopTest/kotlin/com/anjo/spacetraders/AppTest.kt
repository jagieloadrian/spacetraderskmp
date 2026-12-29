package com.anjo.spacetraders

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class AppTest {
    @Test
    fun `should open the server status when the local user starts`() =
        runDesktopComposeUiTest {
            // given
            val services = FakeBackend().on("GET /api/status", STATUS_JSON).services()
            setContent { App(services) }

            // when
            onRoot().performClick()
            waitUntilExactlyOneExists(hasText("Start"))
            onNodeWithText("Start").performClick()

            // then
            waitUntilExactlyOneExists(hasText("Next server reset"))
        }

    @Test
    fun `should offer a retry when the server is unavailable`() =
        runDesktopComposeUiTest {
            // given
            val backend = FakeBackend().fail("GET /api/status", 502, "The game is not available")
            val services = backend.services()
            setContent { App(services) }
            onRoot().performClick()
            waitUntilExactlyOneExists(hasText("Start"))
            onNodeWithText("Start").performClick()
            waitUntilExactlyOneExists(hasText("The game is not available"))

            // when
            backend.on("GET /api/status", STATUS_JSON)
            onNodeWithText("Try again").performClick()

            // then
            waitUntilExactlyOneExists(hasText("Next server reset"))
        }
}
