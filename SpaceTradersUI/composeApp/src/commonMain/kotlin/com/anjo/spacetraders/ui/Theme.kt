package com.anjo.spacetraders.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

object Spacing {
    val small = 8.dp
    val medium = 16.dp
    val field = 24.dp
    val group = 32.dp
}

@Composable
fun SpaceTradersTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val brand = quickSilver()
    val base = Typography()
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography =
            base.copy(
                displaySmall = base.displaySmall.copy(fontFamily = brand),
            ),
        content = content,
    )
}
