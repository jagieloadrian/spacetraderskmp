package com.anjo.spacetraders.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

object Spacing {
    val tiny = 4.dp
    val small = 8.dp
    val medium = 16.dp
    val field = 24.dp
    val group = 32.dp
}

@Composable
fun SpaceTradersTheme(content: @Composable () -> Unit) {
    val brand = quickSilver()
    val base = Typography()
    MaterialTheme(
        colorScheme = RetroColors,
        typography =
            base.copy(
                displaySmall = base.displaySmall.copy(fontFamily = brand),
                headlineMedium = base.headlineMedium.copy(fontFamily = brand),
                titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            ),
        content = content,
    )
}
