package com.anjo.spacetraders

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.systemOf
import com.anjo.spacetraders.presentation.BotsContent
import com.anjo.spacetraders.presentation.BotsViewModel
import com.anjo.spacetraders.presentation.ContractsContent
import com.anjo.spacetraders.presentation.ContractsViewModel
import com.anjo.spacetraders.presentation.FleetContent
import com.anjo.spacetraders.presentation.FleetViewModel
import com.anjo.spacetraders.presentation.GalaxyContent
import com.anjo.spacetraders.presentation.GalaxyViewModel
import com.anjo.spacetraders.presentation.GameViewModel
import com.anjo.spacetraders.presentation.HomeContent
import com.anjo.spacetraders.presentation.HomeViewModel
import com.anjo.spacetraders.presentation.JumpDialog
import com.anjo.spacetraders.presentation.ShipContent
import com.anjo.spacetraders.presentation.ShipViewModel
import com.anjo.spacetraders.presentation.SummaryPanel
import com.anjo.spacetraders.presentation.SummaryStrip
import com.anjo.spacetraders.presentation.SummaryViewModel
import com.anjo.spacetraders.presentation.SystemContent
import com.anjo.spacetraders.presentation.SystemViewModel
import com.anjo.spacetraders.presentation.WaypointContent
import com.anjo.spacetraders.presentation.WaypointViewModel
import com.anjo.spacetraders.presentation.systemOfShip
import com.anjo.spacetraders.ui.GameScreen
import com.anjo.spacetraders.ui.tr
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import spacetradersui.composeapp.generated.resources.Res
import spacetradersui.composeapp.generated.resources.ic_bots
import spacetradersui.composeapp.generated.resources.ic_contracts
import spacetradersui.composeapp.generated.resources.ic_fleet
import spacetradersui.composeapp.generated.resources.ic_home
import spacetradersui.composeapp.generated.resources.ic_systems

private val COMPACT_WIDTH = 600.dp
private val PANEL_MIN_WIDTH = 1100.dp

@Serializable
data object HomeRoute

@Serializable
data object ContractsRoute

@Serializable
data object FleetRoute

@Serializable
data class ShipRoute(
    val symbol: String,
)

@Serializable
data object MapRoute

@Serializable
data object GalaxyRoute

@Serializable
data object BotsRoute

@Serializable
data class SystemRoute(
    val symbol: String,
    val ship: String? = null,
    val place: String? = null,
)

@Serializable
data class WaypointRoute(
    val symbol: String,
)

private val LocalBack = staticCompositionLocalOf<(() -> Unit)?> { null }

private enum class Tab(
    val label: () -> String,
    val icon: DrawableResource,
    val route: Any,
) {
    HOME({ tr("Home") }, Res.drawable.ic_home, HomeRoute),
    CONTRACTS({ tr("Contracts") }, Res.drawable.ic_contracts, ContractsRoute),
    FLEET({ tr("Fleet") }, Res.drawable.ic_fleet, FleetRoute),
    MAP({ tr("Map") }, Res.drawable.ic_systems, MapRoute),
    BOTS({ tr("Bots") }, Res.drawable.ic_bots, BotsRoute),
}

@Composable
fun MainNavigation(api: GameApi) {
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val current = Tab.entries.firstOrNull { tab -> entry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }

    val summaryModel = viewModel { SummaryViewModel(api) }
    val summary by summaryModel.summary.collectAsState()

    fun open(tab: Tab) = navigation.navigate(tab.route) { launchSingleTop = true }

    LaunchedEffect(navigation) { bindHistory(navigation) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val showsPanel = maxWidth >= PANEL_MIN_WIDTH
        if (maxWidth < COMPACT_WIDTH) {
            Column {
                Screens(navigation, api, Modifier.weight(1f))
                summary?.let { SummaryStrip(it) }
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(tab == current, { open(tab) }, { TabIcon(tab) }, label = { Text(tab.label()) })
                    }
                }
            }
        } else {
            Row {
                NavigationRail {
                    Tab.entries.forEach { tab ->
                        NavigationRailItem(tab == current, { open(tab) }, { TabIcon(tab) }, label = { Text(tab.label()) })
                    }
                }
                if (showsPanel) {
                    summary?.let { SummaryPanel(it, { open(Tab.FLEET) }, { open(Tab.BOTS) }, { open(Tab.CONTRACTS) }) }
                }
                Column(Modifier.weight(1f)) {
                    Screens(navigation, api, Modifier.weight(1f))
                    if (!showsPanel) summary?.let { SummaryStrip(it) }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: Tab) {
    Icon(painterResource(tab.icon), contentDescription = null)
}

@Composable
private fun Screens(
    navigation: NavHostController,
    api: GameApi,
    modifier: Modifier,
) {
    fun openWaypoint(symbol: String) = navigation.navigate(WaypointRoute(symbol))

    val entry by navigation.currentBackStackEntryAsState()
    val back = { goBack(navigation) }.takeIf { entry != null && navigation.previousBackStackEntry != null }

    CompositionLocalProvider(LocalBack provides back) {
        NavHost(navigation, startDestination = HomeRoute, modifier = modifier) {
            composable<HomeRoute> {
                val model = viewModel { HomeViewModel(api) }
                val status by model.status.collectAsState()
                val player by model.player.collectAsState()
                val dashboard by model.dashboard.collectAsState()
                ModelScreen(tr("Home"), model, model::refresh) {
                    HomeContent(
                        status,
                        player,
                        dashboard,
                        model::refresh,
                        model,
                        ::openWaypoint,
                        onOpenShip = { navigation.navigate(ShipRoute(it)) },
                        onOpenContracts = { navigation.navigate(ContractsRoute) },
                        onOpenBots = { navigation.navigate(BotsRoute) },
                        onOpenMap = { navigation.navigate(MapRoute) },
                    )
                }
            }
            composable<ContractsRoute> {
                val model = viewModel { ContractsViewModel(api) }
                val state by model.state.collectAsState()
                ModelScreen(
                    tr("Contracts"),
                    model,
                    model::refresh,
                    hint = tr("A contract pays for delivering goods to a place before its deadline."),
                ) {
                    ContractsContent(state, model::refresh, model::accept, model::fulfill, model::deliver)
                }
            }
            composable<FleetRoute> {
                val model = viewModel { FleetViewModel(api) }
                val ships by model.ships.collectAsState()
                ModelScreen(tr("Fleet"), model, model::refresh, hint = tr("Choose a ship to fly it, refuel it or manage its cargo.")) {
                    FleetContent(ships, model::refresh, { navigation.navigate(ShipRoute(it)) })
                }
            }
            composable<BotsRoute> {
                val model = viewModel { BotsViewModel(api) }
                val state by model.state.collectAsState()
                ModelScreen(
                    tr("Bots"),
                    model,
                    model::refresh,
                    hint = tr("A bot flies a ship for you and earns credits, also when this window is closed."),
                ) {
                    BotsContent(state, model)
                }
            }
            composable<ShipRoute> { entry ->
                val symbol = entry.toRoute<ShipRoute>().symbol
                val model = viewModel { ShipViewModel(api, symbol) }
                val state by model.state.collectAsState()
                val jumps by model.jumps.collectAsState()
                ModelScreen(symbol, model, model::refresh) {
                    ShipContent(
                        state,
                        model,
                        ::openWaypoint,
                        onOpenMap = { navigation.navigate(SystemRoute(state.systemOfShip() ?: return@ShipContent, symbol)) },
                    )
                    if (jumps.isNotEmpty()) JumpDialog(jumps, model::jump, model::closeJumps)
                }
            }
            systemScreens(navigation, api, ::openWaypoint)
        }
    }
}

private fun NavGraphBuilder.systemScreens(
    navigation: NavHostController,
    api: GameApi,
    onOpenWaypoint: (String) -> Unit,
) {
    fun openSystem(symbol: String) = navigation.navigate(SystemRoute(symbol))

    fun openShip(symbol: String) = navigation.navigate(ShipRoute(symbol))

    fun openGalaxy() = navigation.navigate(GalaxyRoute)

    composable<MapRoute> {
        val model = viewModel { SystemViewModel(api, null) }
        val state by model.state.collectAsState()
        ModelScreen(tr("Map"), model, model::refresh) {
            SystemContent(state, null, model, onOpenWaypoint, ::openShip, ::openGalaxy, ::openSystem)
        }
    }
    composable<GalaxyRoute> {
        val model = viewModel { GalaxyViewModel(api) }
        val state by model.state.collectAsState()
        ModelScreen(
            tr("Galaxy"),
            model,
            model::refresh,
            hint = tr("Every point is a star system. Point at it to see details, click to enter."),
        ) {
            GalaxyContent(state, model::refresh, model::showMore, ::openSystem)
        }
    }
    composable<SystemRoute> { entry ->
        val route = entry.toRoute<SystemRoute>()
        val model = viewModel { SystemViewModel(api, route.symbol) }
        val state by model.state.collectAsState()
        ModelScreen(route.symbol, model, model::refresh) {
            SystemContent(state, route.ship, model, onOpenWaypoint, ::openShip, ::openGalaxy, ::openSystem, route.place)
        }
    }
    composable<WaypointRoute> { entry ->
        val symbol = entry.toRoute<WaypointRoute>().symbol
        val model = viewModel { WaypointViewModel(api, symbol) }
        val state by model.state.collectAsState()
        ModelScreen(symbol, model, model::refresh) {
            WaypointContent(
                state,
                model,
                ::openSystem,
                onOpenWaypoint,
                ::openShip,
                onSendShip = { navigation.navigate(SystemRoute(systemOf(symbol), place = symbol)) },
            )
        }
    }
}

@Composable
private fun ModelScreen(
    title: String,
    model: GameViewModel,
    onRefresh: () -> Unit,
    hint: String? = null,
    content: @Composable () -> Unit,
) {
    val onBack = LocalBack.current
    val busy by model.busy.collectAsState()
    LaunchedEffect(model) { onRefresh() }
    GameScreen(title, busy, model.messages, onRefresh, onBack, hint, content)
}
