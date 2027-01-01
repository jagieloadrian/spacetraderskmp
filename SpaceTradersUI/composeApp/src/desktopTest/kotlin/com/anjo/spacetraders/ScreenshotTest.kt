package com.anjo.spacetraders

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Construction
import com.anjo.spacetraders.api.ConstructionMaterial
import com.anjo.spacetraders.api.RegistrationSettings
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.presentation.Command
import com.anjo.spacetraders.presentation.CommandNavigation
import com.anjo.spacetraders.presentation.CommandPanel
import com.anjo.spacetraders.presentation.CommandStrip
import com.anjo.spacetraders.presentation.CommandViewModel
import com.anjo.spacetraders.presentation.ContractsContent
import com.anjo.spacetraders.presentation.ContractsState
import com.anjo.spacetraders.presentation.Dashboard
import com.anjo.spacetraders.presentation.FleetContent
import com.anjo.spacetraders.presentation.FleetState
import com.anjo.spacetraders.presentation.FleetViewModel
import com.anjo.spacetraders.presentation.GalaxyContent
import com.anjo.spacetraders.presentation.GalaxyState
import com.anjo.spacetraders.presentation.HomeContent
import com.anjo.spacetraders.presentation.HomeViewModel
import com.anjo.spacetraders.presentation.LoginScreen
import com.anjo.spacetraders.presentation.LoginState
import com.anjo.spacetraders.presentation.Player
import com.anjo.spacetraders.presentation.ShipContent
import com.anjo.spacetraders.presentation.ShipState
import com.anjo.spacetraders.presentation.ShipViewModel
import com.anjo.spacetraders.presentation.SplashContent
import com.anjo.spacetraders.presentation.SystemContent
import com.anjo.spacetraders.presentation.SystemState
import com.anjo.spacetraders.presentation.SystemViewModel
import com.anjo.spacetraders.presentation.WaypointContent
import com.anjo.spacetraders.presentation.WaypointState
import com.anjo.spacetraders.presentation.WaypointViewModel
import com.anjo.spacetraders.ui.GameScreen
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.SpaceBackdrop
import com.anjo.spacetraders.ui.SpaceTradersTheme
import com.anjo.spacetraders.ui.chooseEffects
import io.kotest.matchers.file.shouldExist
import kotlinx.coroutines.flow.emptyFlow
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

private val unusedApi = FakeBackend().services().api
private val homeModel = HomeViewModel(unusedApi)
private val shipModel = ShipViewModel(unusedApi, "ORION-1", Samples.clock)
private val waypointModel = WaypointViewModel(unusedApi, "X1-UA6-H50")

private val commandModel = CommandViewModel(unusedApi, Samples.clock)
private val fleet =
    listOf(
        Samples.emptyShip,
        Samples.flyingShip.copy(cargo = Samples.emptyShip.cargo),
        Samples.distantShip.copy(cargo = Samples.emptyShip.cargo),
    )
private val command = Command(Samples.agent, Dashboard(fleet, Samples.bots.drop(1), Samples.contract), Samples.places, 3_200)

private object NoNavigation : CommandNavigation {
    override fun openShip(symbol: String) = Unit

    override fun openPlace(symbol: String) = Unit

    override fun openShipyards() = Unit

    override fun openAsteroids() = Unit

    override fun openFleet() = Unit

    override fun openHome() = Unit
}

private fun home(player: Player): @Composable () -> Unit =
    {
        HomeContent(
            Loadable.Ready(Samples.status),
            Loadable.Ready(player),
            Loadable.Ready(RegistrationSettings(true, "ORION")),
            command,
            {},
            homeModel,
            commandModel,
            NoNavigation,
            Samples.clock,
        )
    }

private val fleetScreen: @Composable () -> Unit =
    { FleetContent(Loadable.Ready(FleetState(fleet, Samples.bots)), FleetViewModel(unusedApi), {}, Samples.clock) }

private fun ship(
    ship: Ship,
    atShipyard: Boolean = false,
): @Composable () -> Unit =
    {
        val state = ShipState(ship, listOf(Samples.survey), atShipyard = atShipyard)
        ShipContent(Loadable.Ready(state), shipModel, {}, {}, Samples.clock)
    }

private fun system(selected: String?): @Composable () -> Unit =
    {
        val waypoints = mapOf(Samples.waypoint.symbol to Samples.waypoint)
        val state = SystemState(Samples.system, waypoints, listOf(Samples.dockedShip, Samples.flyingShip, Samples.distantShip))
        SystemContent(Loadable.Ready(state), null, SystemViewModel(unusedApi, null), {}, {}, {}, {}, selected, clock = Samples.clock)
    }

private val SCREENS: Map<String, @Composable () -> Unit> =
    mapOf(
        "splash" to { SplashContent(progress = 1f) },
        "login" to { LoginScreen(LoginState(error = "The identity provider is not available"), requiresAccount = true) {} },
        "home" to home(Player.Registered(Samples.agent)),
        "register" to home(Player.Unregistered(Samples.factions, canChangeToken = true)),
        "account" to home(Player.WithoutAccount),
        "contracts" to {
            val contracts = listOf(Samples.contract, Samples.offeredContract)
            ContractsContent(
                Loadable.Ready(ContractsState(contracts, listOf(Samples.dockedShip))),
                {},
                {},
                {},
                { _, _, _ -> },
                Samples.places,
                Samples.clock,
            )
        },
        "fleet" to fleetScreen,
        "ship" to ship(Samples.ship),
        "ship-docked" to ship(Samples.dockedShip),
        "ship-mining" to ship(Samples.miningShip),
        "ship-worn" to ship(Samples.wornShip, atShipyard = true),
        "ship-flying" to ship(Samples.flyingShip),
        "systems" to { GalaxyContent(Loadable.Ready(GalaxyState(Samples.galaxy, 8_498, listOf(Samples.ship))), {}, {}, {}) },
        "system" to system(null),
        "system-selected" to system("X1-UA6-H50"),
        "command" to {
            BoxWithConstraints {
                if (maxWidth < 600.dp) {
                    Column {
                        CommandStrip(command) {}
                        CommandPanel(command, commandModel, NoNavigation, Samples.clock)
                    }
                } else {
                    Row {
                        CommandPanel(command, commandModel, NoNavigation, Samples.clock)
                        fleetScreen()
                    }
                }
            }
        },
        "waypoint" to {
            val state =
                WaypointState(
                    Samples.waypoint,
                    listOf(Samples.dockedShip),
                    market = Samples.market,
                    supplyChain = mapOf("IRON" to listOf("IRON_ORE")),
                    shipyard = Samples.shipyard,
                    construction = Construction(listOf(ConstructionMaterial("IRON_ORE", 1600, 40)), isComplete = false),
                )
            WaypointContent(Loadable.Ready(state), waypointModel, {}, {}, {}, {}, setOf("IRON_ORE"))
        },
        "failed" to { LoadableContent<Unit>(Loadable.Failed("No connection to the server"), {}) {} },
    )

private val FULL_PAGE = setOf("splash", "login")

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
                        SpaceTradersTheme {
                            SpaceBackdrop {
                                val screen = SCREENS.getValue(name)
                                if (name in FULL_PAGE) screen() else GameScreen(name, false, emptyFlow(), {}, content = screen)
                            }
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
