package com.anjo.spacetraders.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.StarSystem
import com.anjo.spacetraders.api.SystemWaypoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

private const val MARGIN = 0.08f
private val STAR = 10.dp
private val ORBIT = 16.dp
private val LABEL_DISTANCE = 10.dp
private val MARKER = 6.dp
private val SHIP = 6.dp
private val SELECTABLE_DISTANCE = 24.dp

class MapProjection(
    waypoints: List<SystemWaypoint>,
    size: Size,
    private val orbit: Float = 16f,
) {
    private val extent = waypoints.maxOfOrNull { hypot(it.x.toFloat(), it.y.toFloat()) }?.let { max(it, 1f) } ?: 1f
    private val radius = minOf(size.width, size.height) / 2 * (1 - MARGIN)
    private val angles =
        waypoints
            .filter { it.orbits != null }
            .groupBy { it.orbits }
            .values
            .flatMap { orbitals -> orbitals.mapIndexed { index, it -> it.symbol to 2 * PI.toFloat() * index / orbitals.size } }
            .toMap()

    val center = Offset(size.width / 2, size.height / 2)

    fun position(waypoint: SystemWaypoint): Offset {
        val distance = hypot(waypoint.x.toFloat(), waypoint.y.toFloat())
        val scale = if (distance == 0f) 0f else radius * sqrt(distance / extent) / distance
        val shift = angles[waypoint.symbol]?.let { Offset(orbit * cos(it), -orbit * sin(it)) } ?: Offset.Zero
        return Offset(center.x + waypoint.x * scale, center.y - waypoint.y * scale) + shift
    }

    fun nearest(
        waypoints: List<SystemWaypoint>,
        tap: Offset,
        within: Float,
    ): SystemWaypoint? =
        waypoints
            .minByOrNull { (position(it) - tap).getDistance() }
            ?.takeIf { (position(it) - tap).getDistance() <= within }
}

@Composable
fun SystemMap(
    system: StarSystem,
    visible: List<SystemWaypoint>,
    ships: List<Ship>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val all = system.waypoints
    val hidden = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = "Map of ${all.size} waypoints. The list shows the same waypoints." }
            .pointerInput(all, visible) {
                detectTapGestures { tap ->
                    MapProjection(all, Size(size.width.toFloat(), size.height.toFloat()), ORBIT.toPx())
                        .nearest(visible, tap, SELECTABLE_DISTANCE.toPx())
                        ?.let { onOpen(it.symbol) }
                }
            },
    ) {
        val projection = MapProjection(all, size, ORBIT.toPx())
        val shown = visible.mapTo(mutableSetOf()) { it.symbol }
        val landmarks = all.filter { it.orbits == null && WaypointKind.of(it.type).isLandmark }
        landmarks.forEach { waypoint ->
            val distance = (projection.position(waypoint) - projection.center).getDistance()
            drawCircle(hidden, distance, projection.center, style = Stroke(1f))
        }
        drawCircle(starColor(system.type), STAR.toPx(), projection.center)
        all.sortedBy { it.symbol in shown }.forEach { waypoint ->
            val kind = WaypointKind.of(waypoint.type)
            with(kind) { drawMarker(projection.position(waypoint), if (waypoint.symbol in shown) kind.color else hidden) }
        }
        val taken = all.mapTo(mutableListOf()) { Rect(projection.position(it), MARKER.toPx()) }

        fun label(
            text: String,
            color: Color,
            anchor: Offset,
        ) {
            val layout = measurer.measure(text, style)
            val place = labelPlace(anchor, layout.size.toSize(), LABEL_DISTANCE.toPx(), taken) ?: return
            taken += place
            drawText(layout, color, place.topLeft)
        }

        ships.groupBy { it.nav.waypointSymbol }.forEach { (symbol, group) ->
            val waypoint = all.firstOrNull { it.symbol == symbol } ?: return@forEach
            val tip = projection.position(waypoint) - Offset(0f, LABEL_DISTANCE.toPx())
            drawShip(tip)
            taken += Rect(tip - Offset(0f, SHIP.toPx()), SHIP.toPx())
            label(group.singleOrNull()?.symbol ?: "${group.size} ships", Color.White, tip - Offset(0f, SHIP.toPx()))
        }
        landmarks.filter { it.symbol in shown }.forEach { waypoint ->
            label(waypoint.symbol.substringAfterLast('-'), labelColor, projection.position(waypoint))
        }
    }
}

fun labelPlace(
    anchor: Offset,
    label: Size,
    distance: Float,
    taken: List<Rect>,
): Rect? =
    listOf(
        Offset(-label.width / 2, distance),
        Offset(-label.width / 2, -distance - label.height),
        Offset(distance, -label.height / 2),
        Offset(-distance - label.width, -label.height / 2),
    ).map { Rect(anchor + it, label) }.firstOrNull { place -> taken.none(place::overlaps) }

private fun DrawScope.drawShip(tip: Offset) {
    val side = SHIP.toPx()
    val path =
        Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(tip.x - side, tip.y - side * 1.5f)
            lineTo(tip.x + side, tip.y - side * 1.5f)
            close()
        }
    drawPath(path, Color.White)
}
