package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Trait
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenList
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.SystemMap
import com.anjo.spacetraders.ui.readable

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
            )
        }
    }
}

@Composable
private fun SystemHeader(
    state: SystemState,
    onShowTrait: (String?) -> Unit,
    onOpen: (String) -> Unit,
) {
    Section("${readable(state.system.type)}, ${state.system.waypoints.size} waypoints") {
        SystemMap(state.system.waypoints, state.visible, onOpen, Modifier.widthIn(max = 480.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            FILTERS.forEach { (label, trait) ->
                FilterChip(selected = trait == state.trait, onClick = { onShowTrait(trait) }, label = { Text(label) })
            }
        }
        if (state.visible.isEmpty()) Note("No waypoint matches the filter.")
    }
}
