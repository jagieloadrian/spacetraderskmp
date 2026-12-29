package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.anjo.spacetraders.api.CargoItem
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipPart
import com.anjo.spacetraders.api.Survey
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenColumn
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.SymbolDialog
import com.anjo.spacetraders.ui.UnitsDialog
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val FLIGHT_MODES = listOf("DRIFT", "STEALTH", "CRUISE", "BURN")
private val REFINED_GOODS =
    listOf("IRON", "COPPER", "SILVER", "GOLD", "ALUMINUM", "PLATINUM", "URANITE", "MERITIUM", "FUEL")

@Composable
fun ShipContent(
    state: Loadable<ShipState>,
    actions: ShipViewModel,
    onOpenWaypoint: (String) -> Unit,
    clock: Clock = Clock.System,
) {
    LoadableContent(state, actions::refresh) { (ship, surveys) ->
        val arrival = ship.nav.route.arrival
        if (ship.nav.isInTransit) {
            LaunchedEffect(arrival) {
                delay((arrival - clock.now()).coerceAtLeast(Duration.ZERO) + 1.seconds)
                actions.refresh()
            }
        }
        ScreenColumn {
            NavigationSection(ship, actions, onOpenWaypoint, clock)
            CargoSection(ship, actions)
            if (!ship.nav.isInTransit) WorkSection(ship, surveys, actions, clock)
            PartsSection("Mounts", ship.mounts, ship.nav.isDocked, actions::remove)
            PartsSection("Modules", ship.modules, ship.nav.isDocked, actions::remove)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionRow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) { content() }
}

@Composable
private fun NavigationSection(
    ship: Ship,
    actions: ShipViewModel,
    onOpenWaypoint: (String) -> Unit,
    clock: Clock,
) {
    var warping by remember { mutableStateOf(false) }
    Section(navigationLabel(ship.nav, clock)) {
        Fact("Role", readable(ship.registration.role))
        Fact("Fuel", "${ship.fuel.current} of ${ship.fuel.capacity}")
        Note("Flight mode")
        ActionRow {
            FLIGHT_MODES.forEach { mode ->
                FilterChip(
                    selected = mode == ship.nav.flightMode,
                    onClick = { actions.setFlightMode(mode) },
                    label = { Text(readable(mode)) },
                )
            }
        }
        ActionRow {
            if (!ship.nav.isInTransit) {
                if (ship.nav.isDocked) {
                    Button(onClick = actions::orbit) { Text("Go to orbit") }
                    FilledTonalButton(onClick = actions::refuel) { Text("Refuel") }
                    OutlinedButton(onClick = actions::negotiateContract) { Text("Negotiate a contract") }
                } else {
                    Button(onClick = { actions.openDestinations(ship) }) { Text("Choose a destination") }
                    FilledTonalButton(onClick = actions::dock) { Text("Dock") }
                    if (ship.modules.any { it.symbol.startsWith("MODULE_WARP_DRIVE") }) {
                        OutlinedButton(onClick = { warping = true }) { Text("Warp to another system") }
                    }
                }
            }
            TextButton(onClick = { onOpenWaypoint(ship.nav.waypointSymbol) }) { Text("Open waypoint") }
        }
    }
    if (warping) {
        SymbolDialog("Warp to another system", "Waypoint", "Start warp", actions::warp) { warping = false }
    }
}

@Composable
private fun CargoSection(
    ship: Ship,
    actions: ShipViewModel,
) {
    var dropping by remember { mutableStateOf<CargoItem?>(null) }
    Section("Cargo, ${ship.cargo.units} of ${ship.cargo.capacity} units") {
        if (ship.cargo.inventory.isEmpty()) Note("The hold is empty. Extract resources or buy goods at a market.")
        ship.cargo.inventory.forEach { item ->
            ItemRow(item.name, "${item.units} units") {
                if (item.symbol.startsWith("MOUNT_") || item.symbol.startsWith("MODULE_")) {
                    TextButton(onClick = { actions.install(item.symbol) }) { Text("Install") }
                }
                TextButton(onClick = { dropping = item }) { Text("Drop") }
            }
        }
    }
    dropping?.let { item ->
        UnitsDialog("Drop ${item.name}", item.units, "Drop cargo", { actions.jettison(item.symbol, it) }) { dropping = null }
    }
}

@Composable
private fun WorkSection(
    ship: Ship,
    surveys: List<Survey>,
    actions: ShipViewModel,
    clock: Clock,
) {
    val canSurvey = ship.mounts.any { it.symbol.startsWith("MOUNT_SURVEYOR") }
    val canExtract = ship.mounts.any { it.symbol.startsWith("MOUNT_MINING_LASER") }
    val canSiphon = ship.mounts.any { it.symbol.startsWith("MOUNT_GAS_SIPHON") }
    val canRefine = ship.modules.any { "REFINERY" in it.symbol }
    if (!canSurvey && !canExtract && !canSiphon && !canRefine) return

    var refining by remember { mutableStateOf(false) }
    val cooldown = ship.cooldown.expiration?.let { rememberRemaining(it, clock) } ?: Duration.ZERO
    Section("Extraction") {
        when {
            ship.nav.isDocked -> {
                Note("Go to orbit to extract resources.")
            }

            cooldown.isPositive() -> {
                Note("Ready in ${formatRemaining(cooldown)}")
            }

            else -> {
                ActionRow {
                    if (canExtract) Button(onClick = { actions.extract() }) { Text("Extract") }
                    if (canSurvey) FilledTonalButton(onClick = actions::survey) { Text("Survey") }
                    if (canSiphon) FilledTonalButton(onClick = actions::siphon) { Text("Siphon gas") }
                    if (canRefine) FilledTonalButton(onClick = { refining = true }) { Text("Refine") }
                }
            }
        }
        surveys.forEach { survey ->
            val left = rememberRemaining(survey.expiration, clock)
            ItemRow(
                survey.deposits.joinToString { readable(it.symbol) },
                "${readable(survey.size)} deposit, ${formatRemaining(left)} left",
            ) {
                if (canExtract && !ship.nav.isDocked && !cooldown.isPositive() && left.isPositive()) {
                    TextButton(onClick = { actions.extract(survey) }) { Text("Extract here") }
                }
            }
        }
    }
    if (refining) {
        ChoiceDialog(
            "Choose a product",
            REFINED_GOODS.map { Choice(it, readable(it)) },
            "No product matches the filter",
            actions::refine,
        ) { refining = false }
    }
}

@Composable
private fun PartsSection(
    title: String,
    parts: List<ShipPart>,
    canRemove: Boolean,
    onRemove: (String) -> Unit,
) {
    Section(title) {
        if (parts.isEmpty()) Note("Nothing is installed.")
        parts.forEach { part ->
            ItemRow(part.name, "") {
                if (canRemove) TextButton(onClick = { onRemove(part.symbol) }) { Text("Remove") }
            }
        }
        if (parts.isNotEmpty() && !canRemove) Note("Dock at a shipyard to change the equipment.")
    }
}

@Composable
fun DestinationDialog(
    destinations: Destinations,
    onNavigate: (String) -> Unit,
    onJump: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val jumps = destinations.jumpConnections.map { Choice(it, it, "Jump gate connection") }
    val waypoints = destinations.waypoints.map { Choice(it.symbol, it.symbol, "${readable(it.type)} at ${it.x}, ${it.y}") }
    ChoiceDialog(
        "Choose a destination",
        jumps + waypoints,
        "No waypoint matches the filter",
        onChoose = { if (it in destinations.jumpConnections) onJump(it) else onNavigate(it) },
        onDismiss = onDismiss,
    )
}
