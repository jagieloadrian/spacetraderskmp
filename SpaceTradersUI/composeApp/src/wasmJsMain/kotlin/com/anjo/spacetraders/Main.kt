package com.anjo.spacetraders

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.anjo.spacetraders.ui.restoreEffects
import com.anjo.spacetraders.ui.restoreLanguage
import kotlinx.browser.document

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    startServices()
    restoreLanguage()
    restoreEffects()
    ComposeViewport(checkNotNull(document.body) { "The page has no body" }) {
        App()
    }
}
