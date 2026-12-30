package com.anjo.spacetraders.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.StarSystem
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.ActionRow
import com.anjo.spacetraders.ui.Callout
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.MapNode
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.SpaceMap
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.StatusTag
import com.anjo.spacetraders.ui.drawStar
import com.anjo.spacetraders.ui.formatNumber
import com.anjo.spacetraders.ui.labelPlace
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.starColor
import com.anjo.spacetraders.ui.tr

private val SYSTEM_SYMBOL = Regex("[A-Z0-9]+-[A-Z0-9]+")
private val STAR = 6.dp
private val MARGIN = 40.dp

@Composable
fun GalaxyContent(
    state: Loadable<GalaxyState>,
    onRetry: () -> Unit,
    onShowMore: () -> Unit,
    onOpen: (String) -> Unit,
) {
    LoadableContent(state, onRetry) { galaxy ->
        Column {
            Column(Modifier.padding(horizontal = Spacing.medium)) {
                SystemSearch(onOpen)
                if (galaxy.systems.size < galaxy.total) {
                    ActionRow {
                        Note(
                            tr(
                                "Shown star systems: {0} of {1}",
                                formatNumber(galaxy.systems.size.toLong()),
                                formatNumber(galaxy.total.toLong()),
                            ),
                        )
                        TextButton(onClick = onShowMore) { Text(tr("Show more")) }
                    }
                }
            }
            GalaxyMap(galaxy.systems, galaxy.ships, onOpen, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SystemSearch(onOpen: (String) -> Unit) {
    var symbol by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }

    fun open() {
        val normalized = symbol.trim().uppercase()
        error = !SYSTEM_SYMBOL.matches(normalized)
        if (!error) onOpen(normalized)
    }

    ActionRow {
        OutlinedTextField(
            value = symbol,
            onValueChange = { symbol = it },
            label = { Text(tr("System symbol")) },
            isError = error,
            supportingText = { Text(tr("For example X1-UA6")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { open() }),
        )
        OutlinedButton(onClick = ::open) { Text(tr("Open system")) }
    }
}

@Composable
private fun GalaxyMap(
    systems: List<StarSystem>,
    ships: List<Ship>,
    onOpen: (String) -> Unit,
    modifier: Modifier,
) {
    var pointed by remember { mutableStateOf<String?>(null) }
    val fleets = ships.groupBy { it.nav.systemSymbol }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    SpaceMap(modifier) { size ->
        val margin = MARGIN.value * LocalDensity.current.density
        val positions = remember(systems, size) { galaxyPositions(systems, size, margin) }
        Canvas(Modifier.fillMaxSize()) {
            systems.forEach { drawStar(positions.getValue(it.symbol), STAR.toPx(), starColor(it.type)) }
            val taken = positions.values.mapTo(mutableListOf()) { Rect(it, STAR.toPx()) }
            systems.filter { it.symbol in fleets }.forEach { system ->
                val layout = measurer.measure(tr("Your ships: {0}", fleets.getValue(system.symbol).size), labelStyle)
                val place = labelPlace(positions.getValue(system.symbol), layout.size.toSize(), STAR.toPx() * 2, taken)
                if (place != null) drawText(layout, Accent.yellow, place.topLeft)
                drawCircle(
                    Accent.yellow,
                    STAR.toPx() * 2,
                    positions.getValue(system.symbol),
                    style = Stroke(2.dp.toPx()),
                )
            }
        }
        systems.forEach { system ->
            MapNode(
                positions.getValue(system.symbol),
                system.symbol,
                selected = false,
                onPoint = {
                    if (it) {
                        pointed = system.symbol
                    } else if (pointed == system.symbol) {
                        pointed = null
                    }
                },
                onClick = { onOpen(system.symbol) },
            )
        }
        systems.firstOrNull { it.symbol == pointed }?.let { system ->
            Callout(positions.getValue(system.symbol), size) {
                Text(system.symbol, style = MaterialTheme.typography.titleMedium)
                Text(readable(system.type), color = starColor(system.type))
                Note(tr("Places to visit: {0}", system.waypoints.size))
                fleets[system.symbol]?.forEach { StatusTag(it.symbol, Accent.green) }
                Note(tr("Click to look inside."))
            }
        }
    }
}

fun galaxyPositions(
    systems: List<StarSystem>,
    size: Size,
    margin: Float,
): Map<String, Offset> {
    if (systems.isEmpty()) return emptyMap()
    val left = systems.minOf { it.x }
    val bottom = systems.minOf { it.y }
    val width = (systems.maxOf { it.x } - left).coerceAtLeast(1)
    val height = (systems.maxOf { it.y } - bottom).coerceAtLeast(1)
    val across = (size.width - 2 * margin).coerceAtLeast(1f)
    val down = (size.height - 2 * margin).coerceAtLeast(1f)
    return systems.associate {
        it.symbol to Offset(margin + (it.x - left) * across / width, size.height - margin - (it.y - bottom) * down / height)
    }
}
