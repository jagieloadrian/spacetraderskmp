package com.anjo.spacetraders

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.anjo.spacetraders.ui.restoreEffects
import com.anjo.spacetraders.ui.restoreLanguage
import kotlinx.browser.document

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    restoreLanguage()
    restoreEffects()
    ComposeViewport(document.body!!) {
        App()
    }
}
