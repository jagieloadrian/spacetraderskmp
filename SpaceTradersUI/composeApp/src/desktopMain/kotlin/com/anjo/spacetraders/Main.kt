package com.anjo.spacetraders

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.anjo.spacetraders.ui.restoreEffects
import com.anjo.spacetraders.ui.restoreLanguage
import org.jetbrains.compose.resources.painterResource
import spacetradersui.composeapp.generated.resources.Res
import spacetradersui.composeapp.generated.resources.app_icon

fun main() {
    startServices()
    restoreLanguage()
    restoreEffects()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Space Traders",
            icon = painterResource(Res.drawable.app_icon),
            state = rememberWindowState(placement = WindowPlacement.Maximized),
        ) {
            App()
        }
    }
}
