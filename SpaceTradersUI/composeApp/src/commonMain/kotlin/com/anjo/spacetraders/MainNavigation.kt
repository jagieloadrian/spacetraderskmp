package com.anjo.spacetraders

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.anjo.spacetraders.api.systemOf
import com.anjo.spacetraders.presentation.CommandNavigation
import com.anjo.spacetraders.presentation.CommandPanel
import com.anjo.spacetraders.presentation.CommandStrip
import com.anjo.spacetraders.presentation.CommandViewModel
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
import com.anjo.spacetraders.presentation.MapFilter
import com.anjo.spacetraders.presentation.ServiceDialog
import com.anjo.spacetraders.presentation.ShipContent
import com.anjo.spacetraders.presentation.ShipViewModel
import com.anjo.spacetraders.presentation.SystemContent
import com.anjo.spacetraders.presentation.SystemViewModel
import com.anjo.spacetraders.presentation.WaypointContent
import com.anjo.spacetraders.presentation.WaypointViewModel
import com.anjo.spacetraders.presentation.systemOfShip
import com.anjo.spacetraders.ui.BAR_ALPHA
import com.anjo.spacetraders.ui.GameScreen
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.motion
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.merge
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import spacetradersui.composeapp.generated.resources.Res
import spacetradersui.composeapp.generated.resources.ic_contracts
import spacetradersui.composeapp.generated.resources.ic_fleet
import spacetradersui.composeapp.generated.resources.ic_home
import spacetradersui.composeapp.generated.resources.ic_systems

private val COMPACT_WIDTH = 600.dp
private const val SCREEN_MILLIS = 300
private const val FAR = 0.92f
private const val NEAR = 1.12f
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
data class FinderRoute(
    val mining: Boolean,
)

@Serializable
data object GalaxyRoute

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

private class Shell(
    val command: CommandViewModel,
    val onBack: (() -> Unit)?,
)

private val LocalShell = staticCompositionLocalOf<Shell> { error("No shell") }

private enum class Tab(
    val label: () -> String,
    val icon: DrawableResource,
    val route: Any,
) {
    HOME({ tr("Home") }, Res.drawable.ic_home, HomeRoute),
    CONTRACTS({ tr("Contracts") }, Res.drawable.ic_contracts, ContractsRoute),
    FLEET({ tr("Fleet") }, Res.drawable.ic_fleet, FleetRoute),
    MAP({ tr("Map") }, Res.drawable.ic_systems, MapRoute),
}

@Composable
fun MainNavigation() {
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val current = Tab.entries.firstOrNull { tab -> entry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }

    val commandModel = koinViewModel<CommandViewModel>()
    val command by commandModel.command.collectAsStateWithLifecycle()

    fun open(tab: Tab) = navigation.navigate(tab.route) { launchSingleTop = true }

    val links = remember(navigation) { links(navigation) }

    LaunchedEffect(navigation) { bindHistory(navigation) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val showsPanel = maxWidth >= PANEL_MIN_WIDTH
        if (maxWidth < COMPACT_WIDTH) {
            Column {
                Screens(navigation, commandModel, links, Modifier.weight(1f))
                command?.let { CommandStrip(it, links::openHome) }
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = BAR_ALPHA)) {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(tab == current, { open(tab) }, { TabIcon(tab) }, label = { Text(tab.label()) })
                    }
                }
            }
        } else {
            Row {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = BAR_ALPHA)) {
                    Tab.entries.forEach { tab ->
                        NavigationRailItem(tab == current, { open(tab) }, { TabIcon(tab) }, label = { Text(tab.label()) })
                    }
                }
                if (showsPanel) {
                    if (current != Tab.HOME) command?.let { CommandPanel(it, commandModel, links) }
                }
                Column(Modifier.weight(1f)) {
                    Screens(navigation, commandModel, links, Modifier.weight(1f))
                    if (!showsPanel) command?.let { CommandStrip(it, links::openHome) }
                }
            }
        }
    }
}

private fun links(navigation: NavHostController) =
    object : CommandNavigation {
        override fun openShip(symbol: String) = navigation.openOther(ShipRoute(symbol))

        override fun openPlace(symbol: String) = navigation.openOther(WaypointRoute(symbol))

        override fun openShipyards() = navigation.openOther(FinderRoute(mining = false))

        override fun openAsteroids() = navigation.openOther(FinderRoute(mining = true))

        override fun openFleet() = navigation.navigate(FleetRoute) { launchSingleTop = true }

        override fun openHome() = navigation.navigate(HomeRoute) { launchSingleTop = true }
    }

@Composable
private fun TabIcon(tab: Tab) {
    Icon(painterResource(tab.icon), contentDescription = null)
}

@Composable
private fun Screens(
    navigation: NavHostController,
    commandModel: CommandViewModel,
    links: CommandNavigation,
    modifier: Modifier,
) {
    fun openWaypoint(symbol: String) = navigation.open(WaypointRoute(symbol))

    val entry by navigation.currentBackStackEntryAsState()
    val canGoBack = entry != null && navigation.previousBackStackEntry != null
    val shell =
        remember(navigation, commandModel, canGoBack) {
            Shell(commandModel, { goBack(navigation) }.takeIf { canGoBack })
        }

    val command by commandModel.command.collectAsStateWithLifecycle()

    CompositionLocalProvider(LocalShell provides shell) {
        NavHost(
            navigation,
            startDestination = HomeRoute,
            modifier = modifier,
            enterTransition = { fadeIn(motion(SCREEN_MILLIS)) + scaleIn(motion(SCREEN_MILLIS), FAR) },
            exitTransition = { fadeOut(motion(SCREEN_MILLIS)) + scaleOut(motion(SCREEN_MILLIS), NEAR) },
            popEnterTransition = { fadeIn(motion(SCREEN_MILLIS)) + scaleIn(motion(SCREEN_MILLIS), NEAR) },
            popExitTransition = { fadeOut(motion(SCREEN_MILLIS)) + scaleOut(motion(SCREEN_MILLIS), FAR) },
        ) {
            composable<HomeRoute> {
                val model = koinViewModel<HomeViewModel>()
                val status by model.status.collectAsStateWithLifecycle()
                val player by model.player.collectAsStateWithLifecycle()
                val registration by model.registration.collectAsStateWithLifecycle()
                LaunchedEffect(command?.agent?.symbol) { model.follow(command?.agent?.symbol) }
                ModelScreen(tr("Home"), model, model::refresh) {
                    HomeContent(status, player, registration, command, {
                        model.refresh()
                        commandModel.reload()
                    }, model, commandModel, links)
                }
            }
            composable<ContractsRoute> {
                val model = koinViewModel<ContractsViewModel>()
                val state by model.state.collectAsStateWithLifecycle()
                val parked =
                    command
                        ?.dashboard
                        ?.ships
                        ?.filter { !it.nav.isInTransit }
                        ?.map { it.symbol to it.nav.waypointSymbol }
                LaunchedEffect(parked) { if (state is Loadable.Ready) model.poll() }
                ModelScreen(
                    tr("Contracts"),
                    model,
                    model::refresh,
                    hint = tr("A contract pays for delivering goods to a place before its deadline."),
                ) {
                    ContractsContent(state, model::refresh, model::accept, model::fulfill, model::deliver, command?.places.orEmpty())
                }
            }
            composable<FleetRoute> {
                val model = koinViewModel<FleetViewModel>()
                val state by model.state.collectAsStateWithLifecycle()
                ModelScreen(
                    tr("Fleet"),
                    model,
                    model::refresh,
                    hint = tr("Choose a ship to fly it, or give it a bot that earns credits also when this window is closed."),
                ) {
                    FleetContent(state, model, { navigation.open(ShipRoute(it)) })
                }
            }
            composable<ShipRoute> { entry ->
                val symbol = entry.toRoute<ShipRoute>().symbol
                val model = koinViewModel<ShipViewModel> { parametersOf(symbol) }
                val state by model.state.collectAsStateWithLifecycle()
                val jumps by model.jumps.collectAsStateWithLifecycle()
                val offer by model.offer.collectAsStateWithLifecycle()
                val scrapped by model.scrapped.collectAsStateWithLifecycle()
                val shell = LocalShell.current
                LaunchedEffect(scrapped) {
                    if (scrapped) {
                        shell.command.reload()
                        shell.onBack?.invoke()
                    }
                }
                ModelScreen(symbol, model, model::refresh) {
                    ShipContent(
                        state,
                        model,
                        ::openWaypoint,
                        onOpenMap = { navigation.open(SystemRoute(state.systemOfShip() ?: return@ShipContent, symbol)) },
                    )
                    offer?.let { ServiceDialog(symbol, it, model) }
                    if (jumps.isNotEmpty()) JumpDialog(jumps, model::jump, model::closeJumps)
                }
            }
            systemScreens(navigation, commandModel, ::openWaypoint)
        }
    }
}

private fun NavHostController.open(route: Any) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navigate(route)
}

private inline fun <reified T : Any> NavHostController.openOther(route: T) {
    val current = currentBackStackEntry?.takeIf { it.destination.hasRoute<T>() }?.toRoute<T>()
    if (current != route) open(route)
}

private fun NavGraphBuilder.systemScreens(
    navigation: NavHostController,
    commandModel: CommandViewModel,
    onOpenWaypoint: (String) -> Unit,
) {
    fun openSystem(symbol: String) = navigation.open(SystemRoute(symbol))

    fun openShip(symbol: String) = navigation.open(ShipRoute(symbol))

    fun openGalaxy() = navigation.open(GalaxyRoute)

    composable<MapRoute> {
        val model = koinViewModel<SystemViewModel> { parametersOf(null) }
        val state by model.state.collectAsStateWithLifecycle()
        ModelScreen(tr("Map"), model, model::refresh, model::reload) {
            SystemContent(state, null, model, onOpenWaypoint, ::openShip, ::openGalaxy, ::openSystem)
        }
    }
    composable<FinderRoute> { entry ->
        val mining = entry.toRoute<FinderRoute>().mining
        val filter = if (mining) MapFilter.MINING else MapFilter.SHIPYARDS
        val model = koinViewModel<SystemViewModel> { parametersOf(null) }
        val state by model.state.collectAsStateWithLifecycle()
        val hint =
            when {
                mining -> tr("Choose an asteroid and send a ship with a laser there. Then extract ore on the screen of the ship.")
                else -> tr("Choose a shipyard and send a ship there to see prices and buy.")
            }
        ModelScreen(if (mining) tr("Mining") else tr("Shipyards"), model, model::refresh, model::reload, hint) {
            SystemContent(state, null, model, onOpenWaypoint, ::openShip, ::openGalaxy, ::openSystem, initialFilter = filter)
        }
    }
    composable<GalaxyRoute> {
        val model = koinViewModel<GalaxyViewModel>()
        val state by model.state.collectAsStateWithLifecycle()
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
        val model = koinViewModel<SystemViewModel> { parametersOf(route.symbol) }
        val state by model.state.collectAsStateWithLifecycle()
        ModelScreen(route.symbol, model, model::refresh, model::reload) {
            SystemContent(state, route.ship, model, onOpenWaypoint, ::openShip, ::openGalaxy, ::openSystem, route.place)
        }
    }
    composable<WaypointRoute> { entry ->
        val symbol = entry.toRoute<WaypointRoute>().symbol
        val model = koinViewModel<WaypointViewModel> { parametersOf(symbol) }
        val state by model.state.collectAsStateWithLifecycle()
        val command by commandModel.command.collectAsStateWithLifecycle()
        ModelScreen(symbol, model, model::refresh) {
            WaypointContent(
                state,
                model,
                ::openSystem,
                onOpenWaypoint,
                ::openShip,
                onSendShip = { navigation.open(SystemRoute(systemOf(symbol), place = symbol)) },
                ordered = command?.ordered.orEmpty(),
            )
        }
    }
}

@Composable
private fun ModelScreen(
    title: String,
    model: GameViewModel,
    onRefresh: () -> Unit,
    onReload: () -> Unit = onRefresh,
    hint: String? = null,
    content: @Composable () -> Unit,
) {
    val shell = LocalShell.current
    val busy by model.busy.collectAsStateWithLifecycle()
    val commandBusy by shell.command.busy.collectAsStateWithLifecycle()
    val commandActions by shell.command.actions.collectAsStateWithLifecycle()
    val messages = remember(model, shell.command) { merge(model.messages, shell.command.messages) }
    LaunchedEffect(model, commandActions) { onRefresh() }
    val reload = {
        onReload()
        shell.command.reload()
    }
    GameScreen(title, busy || commandBusy, messages, reload, shell.onBack, hint, content)
}
