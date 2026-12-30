package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Trait
import com.anjo.spacetraders.ui.ActionRow
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenList
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.SystemMap
import com.anjo.spacetraders.ui.WaypointKind
import com.anjo.spacetraders.ui.WaypointMarker
import com.anjo.spacetraders.ui.readable

private val MAP_WIDTH = 640.dp
private val FILTERS = listOf("All" to null, "Marketplaces" to Trait.MARKETPLACE, "Shipyards" to Trait.SHIPYARD)

@Composable
fun SystemContent(
    state: Loadable<SystemState>,
    onRetry: () -> Unit,
    onShowTrait: (String?) -> Unit,
    onOpen: (String) -> Unit,
) {
    LoadableContent(state, onRetry) { current ->
        ScreenList(current.visible, { it.symbol }, header = { SystemHeader(current, onShowTrait, onOpen) }) { waypoint ->
            ItemRow(
                waypoint.symbol,
                "${readable(waypoint.type)} at ${waypoint.x}, ${waypoint.y}",
                onClick = { onOpen(waypoint.symbol) },
                leading = { WaypointMarker(WaypointKind.of(waypoint.type)) },
            ) {
                current
                    .shipsLabel(
                        waypoint.symbol,
                    )?.let { Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End) }
            }
        }
    }
}

private fun SystemState.shipsLabel(waypoint: String): String? {
    val (flying, arrived) = ships.filter { it.nav.waypointSymbol == waypoint }.partition { it.nav.isInTransit }
    val here = arrived.singleOrNull()?.let { "${it.symbol} is here" } ?: "${arrived.size} ships are here"
    val coming = flying.singleOrNull()?.let { "${it.symbol} is on the way" } ?: "${flying.size} ships are on the way"
    return listOfNotNull(here.takeIf { arrived.isNotEmpty() }, coming.takeIf { flying.isNotEmpty() })
        .joinToString("\n")
        .ifEmpty { null }
}

@Composable
private fun SystemHeader(
    state: SystemState,
    onShowTrait: (String?) -> Unit,
    onOpen: (String) -> Unit,
) {
    Section("${readable(state.system.type)}, ${state.system.waypoints.size} waypoints") {
        SystemMap(state.system, state.visible, state.ships, onOpen, Modifier.widthIn(max = MAP_WIDTH))
        ActionRow {
            state.system.waypoints.map { WaypointKind.of(it.type) }.distinct().sorted().forEach { kind ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WaypointMarker(kind)
                    Text(kind.label, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        ActionRow {
            FILTERS.forEach { (label, trait) ->
                FilterChip(selected = trait == state.trait, onClick = { onShowTrait(trait) }, label = { Text(label) })
            }
        }
        Note("The map is not to scale. Tap a waypoint to open it.")
        if (state.visible.isEmpty()) Note("No waypoint matches the filter.")
    }
}
