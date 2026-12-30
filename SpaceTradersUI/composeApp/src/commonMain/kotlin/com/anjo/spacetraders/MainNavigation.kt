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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.anjo.spacetraders.presentation.BotsContent
import com.anjo.spacetraders.presentation.BotsViewModel
import com.anjo.spacetraders.presentation.ContractsContent
import com.anjo.spacetraders.presentation.ContractsViewModel
import com.anjo.spacetraders.presentation.DestinationDialog
import com.anjo.spacetraders.presentation.FleetContent
import com.anjo.spacetraders.presentation.FleetViewModel
import com.anjo.spacetraders.presentation.GameViewModel
import com.anjo.spacetraders.presentation.HomeContent
import com.anjo.spacetraders.presentation.HomeViewModel
import com.anjo.spacetraders.presentation.ShipContent
import com.anjo.spacetraders.presentation.ShipViewModel
import com.anjo.spacetraders.presentation.SystemContent
import com.anjo.spacetraders.presentation.SystemViewModel
import com.anjo.spacetraders.presentation.SystemsContent
import com.anjo.spacetraders.presentation.SystemsViewModel
import com.anjo.spacetraders.presentation.WaypointContent
import com.anjo.spacetraders.presentation.WaypointViewModel
import com.anjo.spacetraders.ui.GameScreen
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
data object SystemsRoute

@Serializable
data object BotsRoute

@Serializable
data class SystemRoute(
    val symbol: String,
)

@Serializable
data class WaypointRoute(
    val symbol: String,
)

private enum class Tab(
    val label: String,
    val icon: DrawableResource,
    val route: Any,
) {
    HOME("Home", Res.drawable.ic_home, HomeRoute),
    CONTRACTS("Contracts", Res.drawable.ic_contracts, ContractsRoute),
    FLEET("Fleet", Res.drawable.ic_fleet, FleetRoute),
    SYSTEMS("Systems", Res.drawable.ic_systems, SystemsRoute),
    BOTS("Bots", Res.drawable.ic_bots, BotsRoute),
}

@Composable
fun MainNavigation(api: GameApi) {
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val current = Tab.entries.firstOrNull { tab -> entry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }

    fun open(tab: Tab) {
        navigation.navigate(tab.route) {
            popUpTo(HomeRoute) { inclusive = tab == Tab.HOME }
            launchSingleTop = true
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < COMPACT_WIDTH) {
            Column {
                Screens(navigation, api, Modifier.weight(1f))
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(tab == current, { open(tab) }, { TabIcon(tab) }, label = { Text(tab.label) })
                    }
                }
            }
        } else {
            Row {
                NavigationRail {
                    Tab.entries.forEach { tab ->
                        NavigationRailItem(tab == current, { open(tab) }, { TabIcon(tab) }, label = { Text(tab.label) })
                    }
                }
                Screens(navigation, api, Modifier.weight(1f))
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

    fun back() {
        navigation.popBackStack()
    }

    NavHost(navigation, startDestination = HomeRoute, modifier = modifier) {
        composable<HomeRoute> {
            val model = viewModel { HomeViewModel(api) }
            val status by model.status.collectAsState()
            val player by model.player.collectAsState()
            val dashboard by model.dashboard.collectAsState()
            ModelScreen("Home", model, model::refresh) {
                HomeContent(
                    status,
                    player,
                    dashboard,
                    model::refresh,
                    model,
                    ::openWaypoint,
                    onOpenShip = { navigation.navigate(ShipRoute(it)) },
                    onOpenContracts = { navigation.navigate(ContractsRoute) },
                )
            }
        }
        composable<ContractsRoute> {
            val model = viewModel { ContractsViewModel(api) }
            val state by model.state.collectAsState()
            ModelScreen("Contracts", model, model::refresh) {
                ContractsContent(state, model::refresh, model::accept, model::fulfill, model::deliver)
            }
        }
        composable<FleetRoute> {
            val model = viewModel { FleetViewModel(api) }
            val ships by model.ships.collectAsState()
            ModelScreen("Fleet", model, model::refresh) {
                FleetContent(ships, model::refresh, { navigation.navigate(ShipRoute(it)) })
            }
        }
        composable<BotsRoute> {
            val model = viewModel { BotsViewModel(api) }
            val state by model.state.collectAsState()
            ModelScreen("Bots", model, model::refresh) { BotsContent(state, model) }
        }
        composable<ShipRoute> { entry ->
            val symbol = entry.toRoute<ShipRoute>().symbol
            val model = viewModel { ShipViewModel(api, symbol) }
            val state by model.state.collectAsState()
            val destinations by model.destinations.collectAsState()
            ModelScreen(symbol, model, model::refresh, ::back) {
                ShipContent(state, model, ::openWaypoint)
                destinations?.let { DestinationDialog(it, model::navigate, model::jump, model::closeDestinations) }
            }
        }
        systemScreens(navigation, api, ::openWaypoint, ::back)
    }
}

private fun NavGraphBuilder.systemScreens(
    navigation: NavHostController,
    api: GameApi,
    onOpenWaypoint: (String) -> Unit,
    onBack: () -> Unit,
) {
    fun openSystem(symbol: String) = navigation.navigate(SystemRoute(symbol))

    composable<SystemsRoute> {
        val model = viewModel { SystemsViewModel(api) }
        val page by model.page.collectAsState()
        ModelScreen("Systems", model, model::refresh) {
            SystemsContent(page, model::show, model::refresh, ::openSystem)
        }
    }
    composable<SystemRoute> { entry ->
        val symbol = entry.toRoute<SystemRoute>().symbol
        val model = viewModel { SystemViewModel(api, symbol) }
        val state by model.state.collectAsState()
        ModelScreen(symbol, model, model::refresh, onBack) {
            SystemContent(state, model::refresh, model::showTrait, onOpenWaypoint)
        }
    }
    composable<WaypointRoute> { entry ->
        val symbol = entry.toRoute<WaypointRoute>().symbol
        val model = viewModel { WaypointViewModel(api, symbol) }
        val state by model.state.collectAsState()
        ModelScreen(symbol, model, model::refresh, onBack) {
            WaypointContent(state, model, ::openSystem, onOpenWaypoint)
        }
    }
}

@Composable
private fun ModelScreen(
    title: String,
    model: GameViewModel,
    onRefresh: () -> Unit,
    onBack: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val busy by model.busy.collectAsState()
    LaunchedEffect(model) { onRefresh() }
    GameScreen(title, busy, model.messages, onRefresh, onBack, content)
}
