package com.anjo.spacetraders.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.SystemWaypoint
import kotlin.math.hypot
import kotlin.math.max

private const val MARGIN = 0.05f
private val DOT = 4.dp
private val SELECTABLE_DISTANCE = 24.dp

class MapProjection(
    waypoints: List<SystemWaypoint>,
    private val size: Size,
) {
    private val extent = waypoints.maxOfOrNull { hypot(it.x.toFloat(), it.y.toFloat()) }?.let { max(it, 1f) } ?: 1f
    private val scale = minOf(size.width, size.height) / 2 * (1 - MARGIN) / extent

    val center = Offset(size.width / 2, size.height / 2)

    fun position(waypoint: SystemWaypoint) = Offset(center.x + waypoint.x * scale, center.y - waypoint.y * scale)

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
    all: List<SystemWaypoint>,
    visible: List<SystemWaypoint>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val star = MaterialTheme.colorScheme.tertiary
    val dot = MaterialTheme.colorScheme.primary
    val hidden = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = "Map of ${all.size} waypoints. The list shows the same waypoints." }
            .pointerInput(all, visible) {
                detectTapGestures { tap ->
                    MapProjection(all, Size(size.width.toFloat(), size.height.toFloat()))
                        .nearest(visible, tap, SELECTABLE_DISTANCE.toPx())
                        ?.let { onOpen(it.symbol) }
                }
            },
    ) {
        val projection = MapProjection(all, size)
        val shown = visible.mapTo(mutableSetOf()) { it.symbol }
        drawCircle(star, DOT.toPx() * 2, projection.center)
        all.filter { it.orbits == null }.forEach { waypoint ->
            val position = projection.position(waypoint)
            drawCircle(hidden, (position - projection.center).getDistance(), projection.center, style = Stroke(1f), alpha = 0.3f)
        }
        all.sortedBy { it.symbol in shown }.forEach { waypoint ->
            drawCircle(if (waypoint.symbol in shown) dot else hidden, DOT.toPx(), projection.position(waypoint))
        }
    }
}
