package com.anjo.spacetraders

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Construction
import com.anjo.spacetraders.api.ConstructionMaterial
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.RegistrationSettings
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.auth.AuthorizationCallback
import com.anjo.spacetraders.auth.PendingSignIn
import com.anjo.spacetraders.auth.Session
import com.anjo.spacetraders.auth.SignInBrowser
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
import com.anjo.spacetraders.ui.SpaceBackdrop
import com.anjo.spacetraders.ui.SpaceTradersTheme
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.flow.emptyFlow
import java.io.IOException

private object UnusedBrowser : SignInBrowser {
    override val redirectUri = ""

    override suspend fun authorize(
        url: String,
        pending: PendingSignIn,
    ): AuthorizationCallback = error("A preview does not open a browser")

    override fun takeReturned() = null
}

private object NoNetwork : HttpClientEngineFactory<HttpClientEngineConfig> {
    override fun create(block: HttpClientEngineConfig.() -> Unit): HttpClientEngine =
        object : HttpClientEngineBase("no-network") {
            override val config = HttpClientEngineConfig()

            @InternalAPI
            override suspend fun execute(data: HttpRequestData): HttpResponseData = throw IOException("A preview has no network")
        }
}

private val unusedApi = GameApi(HttpClient(NoNetwork), "", Session(null, UnusedBrowser))
private val homeModel = HomeViewModel(unusedApi)
internal val shipModel = ShipViewModel(unusedApi, "ORION-1", Samples.clock)
private val waypointModel = WaypointViewModel(unusedApi, "X1-UA6-H50")

internal val commandModel = CommandViewModel(unusedApi, Samples.clock)
internal val fleet =
    listOf(
        Samples.emptyShip,
        Samples.flyingShip.copy(cargo = Samples.emptyShip.cargo),
        Samples.distantShip.copy(cargo = Samples.emptyShip.cargo),
    )
internal val command = Command(Samples.agent, Dashboard(fleet, Samples.bots.drop(1), Samples.contract), Samples.places, 3_200)

internal object NoNavigation : CommandNavigation {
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

@Composable
private fun PreviewPage(content: @Composable () -> Unit) = SpaceTradersTheme { SpaceBackdrop(content) }

@Composable
private fun PreviewScreen(
    title: String,
    content: @Composable () -> Unit,
) = PreviewPage { GameScreen(title, false, emptyFlow(), {}, content = content) }

@Preview
@Composable
fun SplashPreview() = PreviewPage { SplashContent(progress = 1f) }

@Preview
@Composable
fun LoginPreview() =
    PreviewPage {
        LoginScreen(LoginState(error = "The identity provider is not available"), requiresAccount = true, {}, {})
    }

@Preview
@Composable
fun HomePreview() = PreviewScreen("Home", home(Player.Registered(Samples.agent)))

@Preview
@Composable
fun RegisterPreview() = PreviewScreen("Home", home(Player.Unregistered(Samples.factions, canChangeToken = true)))

@Preview
@Composable
fun AccountPreview() = PreviewScreen("Home", home(Player.WithoutAccount))

@Preview
@Composable
fun ContractsPreview() =
    PreviewScreen("Contracts") {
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
    }

@Preview
@Composable
fun FleetPreview() = PreviewScreen("Fleet", fleetScreen)

@Preview
@Composable
fun ShipPreview() = PreviewScreen("ORION-1", ship(Samples.ship))

@Preview
@Composable
fun DockedShipPreview() = PreviewScreen("ORION-1", ship(Samples.dockedShip))

@Preview
@Composable
fun MiningShipPreview() = PreviewScreen("ORION-1", ship(Samples.miningShip))

@Preview
@Composable
fun WornShipPreview() = PreviewScreen("ORION-1", ship(Samples.wornShip, atShipyard = true))

@Preview
@Composable
fun FlyingShipPreview() = PreviewScreen("ORION-1", ship(Samples.flyingShip))

@Preview
@Composable
fun GalaxyPreview() =
    PreviewScreen("Galaxy") {
        GalaxyContent(Loadable.Ready(GalaxyState(Samples.galaxy, 8_498, listOf(Samples.ship))), {}, {}, {})
    }

@Preview
@Composable
fun SystemPreview() = PreviewScreen("X1-UA6", system(null))

@Preview
@Composable
fun SelectedPlacePreview() = PreviewScreen("X1-UA6", system("X1-UA6-H50"))

@Preview
@Composable
fun CommandPreview() =
    PreviewScreen("Fleet") {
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
    }

@Preview
@Composable
fun WaypointPreview() =
    PreviewScreen("X1-UA6-H50") {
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
    }

@Preview
@Composable
fun WaitingLoginPreview() = PreviewPage { LoginScreen(LoginState(inProgress = true), requiresAccount = true, {}, {}) }
