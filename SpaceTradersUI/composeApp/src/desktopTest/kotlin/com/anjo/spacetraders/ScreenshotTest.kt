package com.anjo.spacetraders

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.anjo.spacetraders.presentation.LoginScreen
import com.anjo.spacetraders.presentation.LoginState
import com.anjo.spacetraders.presentation.SplashContent
import com.anjo.spacetraders.ui.SpaceTradersTheme
import io.kotest.matchers.file.shouldExist
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

private val SCREENS: Map<String, @Composable () -> Unit> =
    mapOf(
        "splash" to { SplashContent(progress = 1f) },
        "login" to { LoginScreen(LoginState(error = "The identity provider is not available"), requiresAccount = true) {} },
    )

private enum class Variant(
    val width: Int,
    val height: Int,
    val dark: Boolean,
    val fontScale: Float = 1f,
) {
    COMPACT_LIGHT(400, 800, dark = false),
    WIDE_DARK(1280, 800, dark = true),
    LARGE_TEXT(400, 800, dark = true, fontScale = 2f),
}

@OptIn(ExperimentalTestApi::class)
@RunWith(Parameterized::class)
class ScreenshotTest(
    private val name: String,
) {
    @Test
    fun `should render when the size, theme and font scale change`() {
        Variant.entries.forEach { variant ->
            val file = File("build/screenshots/$name-${variant.name.lowercase()}.png")
            file.delete()
            runDesktopComposeUiTest(variant.width, variant.height) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, variant.fontScale)) {
                        SpaceTradersTheme(variant.dark) {
                            Surface(Modifier.fillMaxSize()) { SCREENS.getValue(name)() }
                        }
                    }
                }
                file.parentFile.mkdirs()
                ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)
            }
            file.shouldExist()
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun names() = SCREENS.keys.toList()
    }
}
