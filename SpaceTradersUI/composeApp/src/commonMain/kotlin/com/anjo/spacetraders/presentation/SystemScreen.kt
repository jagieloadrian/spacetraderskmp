package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.RouteWaypoint
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.SystemWaypoint
import com.anjo.spacetraders.api.Trait
import com.anjo.spacetraders.api.Waypoint
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.ActionRow
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.StatusDot
import com.anjo.spacetraders.ui.SystemMap
import com.anjo.spacetraders.ui.WaypointKind
import com.anjo.spacetraders.ui.nameOf
import com.anjo.spacetraders.ui.placeServices
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.shortSymbol
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val WIDE_MAP = 800.dp
private val PANEL_WIDTH = 320.dp
private const val PANEL_SHARE = 0.4f
private val SERVICE_TRAITS = setOf(Trait.MARKETPLACE, Trait.SHIPYARD)

private enum class MapFilter {
    ALL,
    MARKETS,
    SHIPYARDS,
    MINING,
    ;

    fun label() =
        when (this) {
            ALL -> tr("Everything")
            MARKETS -> tr("Markets")
            SHIPYARDS -> tr("Shipyards")
            MINING -> tr("Mining")
        }

    fun shows(
        place: SystemWaypoint,
        details: Waypoint?,
    ) = when (this) {
        ALL -> true
        MARKETS -> details?.hasTrait(Trait.MARKETPLACE) == true
        SHIPYARDS -> details?.hasTrait(Trait.SHIPYARD) == true
        MINING -> WaypointKind.of(place.type).isMined
    }
}

@Composable
fun SystemContent(
    state: Loadable<SystemState>,
    shipToSend: String?,
    actions: SystemViewModel,
    onOpenWaypoint: (String) -> Unit,
    onOpenShip: (String) -> Unit,
    onOpenGalaxy: () -> Unit,
    onOpenSystem: (String) -> Unit,
    initiallySelected: String? = null,
    clock: Clock = Clock.System,
) {
    LoadableContent(state, actions::refresh) { current ->
        var selected by rememberSaveable { mutableStateOf(initiallySelected) }
        var filter by rememberSaveable { mutableStateOf(MapFilter.ALL) }
        var lookedFor by rememberSaveable { mutableStateOf(0) }

        fun findShip() {
            val ship = current.fleet[lookedFor % current.fleet.size]
            lookedFor++
            if (ship.nav.systemSymbol == current.system.symbol) {
                filter = MapFilter.ALL
                selected = ship.nav.waypointSymbol
            } else {
                onOpenSystem(ship.nav.systemSymbol)
            }
        }

        val arrival = current.ships.filter { it.nav.isInTransit }.minOfOrNull { it.nav.route.arrival }
        LaunchedEffect(arrival) {
            if (arrival != null) {
                delay((arrival - clock.now()).coerceAtLeast(Duration.ZERO) + 1.seconds)
                actions.refresh()
            }
        }

        val map: @Composable (Modifier) -> Unit = { modifier ->
            SystemMap(
                current.system,
                current.waypoints,
                current.ships,
                selected,
                { filter.shows(it, current.waypoints[it.symbol]) },
                { selected = it },
                clock,
                modifier,
            )
        }
        val panel: @Composable () -> Unit = {
            val place = current.system.waypoints.firstOrNull { it.symbol == selected }
            if (place == null) {
                SystemPanel(current, shipToSend, onOpenShip, clock)
            } else {
                PlacePanel(place, current, shipToSend, actions, onOpenWaypoint, onOpenShip, clock)
            }
        }
        Column {
            Box(Modifier.padding(horizontal = Spacing.medium)) {
                ActionRow {
                    MapFilter.entries.forEach { FilterChip(it == filter, { filter = it }, { Text(it.label()) }) }
                    if (current.fleet.isNotEmpty()) FilledTonalButton(onClick = ::findShip) { Text(tr("Find my ship")) }
                    OutlinedButton(onClick = onOpenGalaxy) { Text(tr("Show the galaxy")) }
                }
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                if (maxWidth >= WIDE_MAP) {
                    Row {
                        map(Modifier.weight(1f))
                        Box(Modifier.width(PANEL_WIDTH).verticalScroll(rememberScrollState()).padding(Spacing.medium)) { panel() }
                    }
                } else {
                    val panelHeight = maxHeight * PANEL_SHARE
                    Column {
                        map(Modifier.weight(1f))
                        Box(Modifier.heightIn(max = panelHeight).verticalScroll(rememberScrollState()).padding(Spacing.small)) { panel() }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemPanel(
    state: SystemState,
    shipToSend: String?,
    onOpenShip: (String) -> Unit,
    clock: Clock,
) {
    Section(readable(state.system.type)) {
        if (shipToSend == null) {
            Note(tr("Point at a place to see what it offers. Click it to choose it and send a ship there."))
        } else {
            Note(tr("Click the place where {0} should fly.", shipToSend))
        }
        if (state.ships.isEmpty()) Note(tr("None of your ships is in this system."))
        state.ships.forEach { ship ->
            ItemRow(
                ship.symbol,
                navigationLabel(ship.nav, clock),
                onClick = { onOpenShip(ship.symbol) },
                leading = { StatusDot(ship.nav.color) },
            )
        }
    }
}

@Composable
private fun PlacePanel(
    place: SystemWaypoint,
    state: SystemState,
    shipToSend: String?,
    actions: SystemViewModel,
    onOpenWaypoint: (String) -> Unit,
    onOpenShip: (String) -> Unit,
    clock: Clock,
) {
    val details = state.waypoints[place.symbol]
    val services = placeServices(WaypointKind.of(place.type), details)
    val (here, elsewhere) = state.ships.filter { !it.nav.isInTransit }.partition { it.nav.waypointSymbol == place.symbol }
    Section("${readable(place.type)} ${shortSymbol(place.symbol)}") {
        if (services.isEmpty()) Note(tr("Nothing to do here."))
        services.forEach { service ->
            Column {
                Text(service.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Note(service.text)
            }
        }
        details
            ?.traits
            ?.filter { it.symbol !in SERVICE_TRAITS }
            ?.takeIf { it.isNotEmpty() }
            ?.let { traits -> Note(tr("Conditions: {0}", traits.joinToString { nameOf(it.symbol, it.name) })) }
        if (services.isNotEmpty()) {
            FilledTonalButton(onClick = { onOpenWaypoint(place.symbol) }) { Text(tr("Open this place")) }
        }
        here.forEach { ship ->
            ItemRow(ship.symbol, tr("Is here"), onClick = { onOpenShip(ship.symbol) }, leading = { StatusDot(Accent.green) })
        }
        state.ships.filter { it.nav.isInTransit && it.nav.waypointSymbol == place.symbol }.forEach { ship ->
            ItemRow(
                ship.symbol,
                navigationLabel(ship.nav, clock),
                onClick = { onOpenShip(ship.symbol) },
                leading = { StatusDot(ship.nav.color) },
            )
        }
        elsewhere.sortedByDescending { it.symbol == shipToSend }.forEach { ship ->
            val distance =
                ship.nav.route.destination
                    .distanceTo(place)
            val fuel = fuelNeeded(ship, distance)
            Column {
                Button(onClick = { actions.send(ship, place.symbol) }, enabled = fuel <= ship.fuel.current) {
                    Text(tr("Send {0} here", ship.symbol))
                }
                when {
                    ship.fuel.capacity == 0 -> Note(tr("Distance {0}, needs no fuel", distance))
                    fuel <= ship.fuel.current -> Note(tr("Distance {0}, uses {1} of {2} fuel", distance, fuel, ship.fuel.current))
                    else -> Note(tr("Not enough fuel: needs {0}, has {1}. Refuel or choose the drift mode.", fuel, ship.fuel.current))
                }
            }
        }
    }
}

private fun RouteWaypoint.distanceTo(place: SystemWaypoint) = hypot((x - place.x).toFloat(), (y - place.y).toFloat()).roundToInt()

fun fuelNeeded(
    ship: Ship,
    distance: Int,
) = when {
    ship.fuel.capacity == 0 -> 0
    ship.nav.flightMode == "DRIFT" -> 1
    ship.nav.flightMode == "BURN" -> maxOf(distance * 2, 1)
    else -> maxOf(distance, 1)
}
