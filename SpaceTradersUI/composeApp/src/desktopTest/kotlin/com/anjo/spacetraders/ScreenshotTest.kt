package com.anjo.spacetraders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.anjo.spacetraders.ui.chooseEffects
import io.kotest.matchers.file.shouldExist
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

private val SCREENS: Map<String, @Composable () -> Unit> =
    mapOf(
        "splash" to { SplashPreview() },
        "login" to { LoginPreview() },
        "home" to { HomePreview() },
        "register" to { RegisterPreview() },
        "account" to { AccountPreview() },
        "contracts" to { ContractsPreview() },
        "fleet" to { FleetPreview() },
        "ship" to { ShipPreview() },
        "systems" to { GalaxyPreview() },
        "system" to { SystemPreview() },
        "command" to { CommandPreview() },
        "waypoint" to { WaypointPreview() },
        "failed" to { FailedPreview() },
        "ship-docked" to { DockedShipPreview() },
        "ship-mining" to { MiningShipPreview() },
        "ship-worn" to { WornShipPreview() },
        "ship-flying" to { FlyingShipPreview() },
        "system-selected" to { SelectedPlacePreview() },
        "login-waiting" to { WaitingLoginPreview() },
        "part-chip" to { ChipPreview() },
        "part-section" to { SectionPreview() },
        "part-brand" to { BrandPreview() },
        "part-list" to { ListPreview() },
        "part-message" to { MessagePreview() },
        "part-loading" to { LoadingPreview() },
        "part-ship-stage" to { ShipStagePreview() },
        "part-place-stage" to { PlaceStagePreview() },
        "part-hologram" to { HologramPreview() },
        "part-space-map" to { SpaceMapPreview() },
        "part-system-map" to { SystemMapPreview() },
        "part-next-step" to { NextStepPreview() },
        "part-fleet-section" to { FleetSectionPreview() },
        "part-confirm-dialog" to { ConfirmDialogPreview() },
        "part-units-dialog" to { UnitsDialogPreview() },
        "part-choice-dialog" to { ChoiceDialogPreview() },
        "part-symbol-dialog" to { SymbolDialogPreview() },
        "part-bot-dialog" to { BotDialogPreview() },
        "part-service-dialog" to { ServiceDialogPreview() },
        "part-jump-dialog" to { JumpDialogPreview() },
    )

private enum class Variant(
    val width: Int,
    val height: Int,
    val fontScale: Float = 1f,
) {
    COMPACT(400, 800),
    WIDE(1280, 800),
    LARGE_TEXT(400, 800, fontScale = 2f),
}

@OptIn(ExperimentalTestApi::class)
@RunWith(Parameterized::class)
class ScreenshotTest(
    private val name: String,
) {
    @Test
    fun `should render when the size and font scale change`() {
        // given
        chooseEffects(false)

        // when & then
        Variant.entries.forEach { variant ->
            val file = File("build/screenshots/$name-${variant.name.lowercase()}.png")
            file.delete()
            runDesktopComposeUiTest(variant.width, variant.height) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, variant.fontScale)) {
                        SCREENS.getValue(name)()
                    }
                }
                file.parentFile.mkdirs()
                ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", file)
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
