package com.anjo.spacetraders.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

object Accent {
    val red = Color(0xFFFF6B6B)
    val orange = Color(0xFFFF9F45)
    val yellow = Color(0xFFFFD23F)
    val green = Color(0xFF5BE38A)
    val blue = Color(0xFF6CB4FF)
    val magenta = Color(0xFFFF7ADB)
}

private val Ink = Color(0xFF000000)
private val Paper = Color(0xFFF6F3FF)
private val Muted = Color(0xFFC1BAD9)

internal val RetroColors =
    darkColorScheme(
        primary = Accent.yellow,
        onPrimary = Ink,
        primaryContainer = Accent.yellow,
        onPrimaryContainer = Ink,
        inversePrimary = Color(0xFF6B5300),
        secondary = Accent.blue,
        onSecondary = Ink,
        secondaryContainer = Color(0xFF3A3168),
        onSecondaryContainer = Paper,
        tertiary = Accent.magenta,
        onTertiary = Ink,
        background = Ink,
        onBackground = Paper,
        surface = Ink,
        onSurface = Paper,
        surfaceVariant = Color(0xFF2A2447),
        onSurfaceVariant = Muted,
        surfaceTint = Accent.yellow,
        inverseSurface = Paper,
        inverseOnSurface = Color(0xFF1A1630),
        error = Accent.red,
        onError = Ink,
        errorContainer = Color(0xFF7A1F2B),
        onErrorContainer = Color(0xFFFFDADA),
        outline = Color(0xFF8E86AD),
        outlineVariant = Color(0xFF4A4270),
        scrim = Ink,
        surfaceBright = Color(0xFF3A3168),
        surfaceContainerLowest = Ink,
        surfaceContainerLow = Color(0xFF110E20),
        surfaceContainer = Color(0xFF1A1630),
        surfaceContainerHigh = Color(0xFF241F40),
        surfaceContainerHighest = Color(0xFF2E2850),
        surfaceDim = Ink,
    )
