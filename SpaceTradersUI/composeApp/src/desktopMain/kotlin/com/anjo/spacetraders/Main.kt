package com.anjo.spacetraders

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.anjo.spacetraders.ui.restoreEffects
import com.anjo.spacetraders.ui.restoreLanguage

fun main() {
    startServices()
    restoreLanguage()
    restoreEffects()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Space Traders",
            state = rememberWindowState(placement = WindowPlacement.Maximized),
        ) {
            App()
        }
    }
}
