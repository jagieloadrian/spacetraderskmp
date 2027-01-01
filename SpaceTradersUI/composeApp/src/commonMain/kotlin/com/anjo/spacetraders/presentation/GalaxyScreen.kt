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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.anjo.spacetraders.ui.FLIGHT_MILLIS
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.LocalTime
import com.anjo.spacetraders.ui.MapCamera
import com.anjo.spacetraders.ui.MapNode
import com.anjo.spacetraders.ui.MapView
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
import kotlinx.coroutines.launch
import kotlin.math.sin

private val SYSTEM_SYMBOL = Regex("[A-Z0-9]+-[A-Z0-9]+")
private val STAR = 6.dp
private val MARGIN = 40.dp
private val LABEL_DISTANCE = 20.dp
private const val DIMMED = 0.2f
private const val ENTRY_ZOOM = 4.5f

@Composable
fun GalaxyContent(
    state: Loadable<GalaxyState>,
    onRetry: () -> Unit,
    onShowMore: () -> Unit,
    onOpen: (String) -> Unit,
) {
    LoadableContent(state, onRetry) { galaxy ->
        var query by rememberSaveable { mutableStateOf("") }
        val found = findSystems(galaxy.systems, query)
        Column {
            Column(Modifier.padding(horizontal = Spacing.medium)) {
                SystemSearch(query, { query = it }, found, onOpen)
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
            GalaxyMap(galaxy.systems, galaxy.ships, found, query.isNotBlank(), onOpen, Modifier.weight(1f))
        }
    }
}

fun findSystems(
    systems: List<StarSystem>,
    query: String,
): Set<String> {
    val wanted = query.trim()
    if (wanted.isEmpty()) return emptySet()
    return systems.map { it.symbol }.filter { it.contains(wanted, ignoreCase = true) }.toSet()
}

@Composable
private fun SystemSearch(
    query: String,
    onChange: (String) -> Unit,
    found: Set<String>,
    onOpen: (String) -> Unit,
) {
    val typed = query.trim().uppercase()
    val target = found.singleOrNull() ?: typed.takeIf(SYSTEM_SYMBOL::matches)

    ActionRow {
        OutlinedTextField(
            value = query,
            onValueChange = onChange,
            label = { Text(tr("Find a system")) },
            supportingText = {
                Text(
                    when {
                        typed.isEmpty() -> tr("Type a part of the symbol, for example UA6")
                        found.isEmpty() -> tr("No such system on the map")
                        target == null -> tr("Found on the map: {0}. Type more to open one.", found.size)
                        else -> tr("Found on the map: {0}", found.size)
                    },
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { target?.let(onOpen) }),
        )
        OutlinedButton(onClick = { target?.let(onOpen) }, enabled = target != null) {
            Text(if (target == null) tr("Open system") else tr("Open system {0}", target))
        }
    }
}

@Composable
private fun GalaxyMap(
    systems: List<StarSystem>,
    ships: List<Ship>,
    found: Set<String>,
    searching: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier,
) {
    var pointed by remember { mutableStateOf<String?>(null) }
    val fleets = ships.groupBy { it.nav.systemSymbol }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val labelColor = MaterialTheme.colorScheme.onSurface
    val camera = remember { MapCamera() }
    val time = LocalTime.current
    val scope = rememberCoroutineScope()
    SpaceMap(camera, modifier) { size ->
        val margin = MARGIN.value * LocalDensity.current.density
        val positions = remember(systems, size) { galaxyPositions(systems, size, margin) }

        fun position(symbol: String) = camera.view.place(positions.getValue(symbol), size)

        fun enter(symbol: String) {
            scope.launch {
                if (symbol in positions) camera.flyTo(MapView.on(positions.getValue(symbol), ENTRY_ZOOM, size), FLIGHT_MILLIS)
                onOpen(symbol)
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val star = STAR.toPx() * camera.view.bodyScale
            systems.forEachIndexed { index, it ->
                val alpha = if (searching && it.symbol !in found) DIMMED else 1f
                val twinkle = 1f + 0.12f * sin(time.floatValue * 1.4f + index)
                drawStar(position(it.symbol), star * twinkle, starColor(it.type), alpha)
            }
            val taken = systems.mapTo(mutableListOf()) { Rect(position(it.symbol), star) }
            found.forEach { symbol ->
                val layout = measurer.measure(symbol, labelStyle)
                val place = labelPlace(position(symbol), layout.size.toSize(), LABEL_DISTANCE.toPx(), taken) ?: return@forEach
                taken += place
                drawText(layout, labelColor, place.topLeft)
            }
            systems.filter { it.symbol in fleets }.forEach { system ->
                val layout = measurer.measure(tr("Your ships: {0}", fleets.getValue(system.symbol).size), labelStyle)
                val place = labelPlace(position(system.symbol), layout.size.toSize(), star * 2, taken)
                if (place != null) drawText(layout, Accent.yellow, place.topLeft)
                drawCircle(
                    Accent.yellow,
                    star * (2f + 0.25f * sin(time.floatValue * 3f)),
                    position(system.symbol),
                    style = Stroke(2.dp.toPx()),
                )
            }
        }
        systems.forEach { system ->
            MapNode(
                { position(system.symbol) },
                system.symbol,
                selected = system.symbol in found,
                onPoint = {
                    if (it) {
                        pointed = system.symbol
                    } else if (pointed == system.symbol) {
                        pointed = null
                    }
                },
                onClick = { enter(system.symbol) },
            )
        }
        systems.firstOrNull { it.symbol == (pointed ?: found.singleOrNull()) }?.let { system ->
            Callout({ position(system.symbol) }, size) {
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
