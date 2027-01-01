package com.anjo.spacetraders.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.StarSystem
import com.anjo.spacetraders.api.SystemWaypoint
import com.anjo.spacetraders.api.Waypoint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.time.Clock

private const val INNER_ORBIT = 0.22f
private const val OUTER_ORBIT = 0.9f
private const val DIMMED = 0.2f
private val STAR = 20.dp
private val MAP_MARGIN = 44.dp
private val ORBITAL_DISTANCE = 26.dp
private val SHIP = 7.dp
private val FULL_SIZE = 260.dp
private const val SMALLEST_SCALE = 0.5f
private const val PLACE_ZOOM = 1.9f
private const val DASH_SPEED = 14f
private const val TRAIL = 5f

class MapProjection(
    waypoints: List<SystemWaypoint>,
    size: Size,
    margin: Float = 0f,
    private val orbitalDistance: Float = 26f,
) {
    private val landmarks =
        waypoints.filter { it.orbits == null && WaypointKind.of(it.type).isLandmark }.sortedBy { it.distance }
    private val extent = max(waypoints.maxOfOrNull { it.distance } ?: 1f, 1f)
    private val outer = if (extent > (landmarks.lastOrNull()?.distance ?: 0f)) OUTER_ORBIT else 1f
    private val rings =
        landmarks.mapIndexed { index, it ->
            it.symbol to INNER_ORBIT + (outer - INNER_ORBIT) * (if (landmarks.size == 1) 1f else index / (landmarks.size - 1f))
        }
    private val ringOf = rings.toMap()
    private val scale = listOf(0f to INNER_ORBIT / 2) + landmarks.map { it.distance to ringOf.getValue(it.symbol) } + (extent to 1f)
    private val angles =
        waypoints
            .filter { it.orbits != null }
            .groupBy { it.orbits }
            .values
            .flatMap { orbitals -> orbitals.mapIndexed { index, it -> it.symbol to 2 * PI.toFloat() * index / orbitals.size } }
            .toMap()
    private val parents = waypoints.associateBy { it.symbol }

    val center = Offset(size.width / 2, size.height / 2)
    val reach = Size(max(size.width / 2 - margin, 1f), max(minOf(size.height, size.width) / 2 - margin, 1f))
    val orbits = rings.map { it.second }

    fun position(waypoint: SystemWaypoint): Offset {
        val parent = waypoint.orbits?.let(parents::get)
        if (parent != null) {
            val angle = angles.getValue(waypoint.symbol)
            return position(parent) + Offset(orbitalDistance * cos(angle), -orbitalDistance * sin(angle))
        }
        val angle = atan2(waypoint.y.toFloat(), waypoint.x.toFloat())
        val ring = ringOf[waypoint.symbol] ?: ringAt(waypoint.distance)
        return center + Offset(cos(angle) * ring * reach.width, -sin(angle) * ring * reach.height)
    }

    private fun ringAt(distance: Float): Float {
        val above = scale.indexOfFirst { it.first >= distance }.coerceAtLeast(1)
        val (nearDistance, nearRing) = scale[above - 1]
        val (farDistance, farRing) = scale[above]
        val part = if (farDistance == nearDistance) 1f else (distance - nearDistance) / (farDistance - nearDistance)
        return nearRing + (farRing - nearRing) * part
    }
}

private val SystemWaypoint.distance get() = hypot(x.toFloat(), y.toFloat())

fun shortSymbol(waypoint: String) = waypoint.substringAfterLast('-')

@Composable
fun SystemMap(
    system: StarSystem,
    waypoints: Map<String, Waypoint>,
    ships: List<Ship>,
    selected: String?,
    isShown: (SystemWaypoint) -> Boolean,
    onSelect: (String) -> Unit,
    clock: Clock,
    modifier: Modifier = Modifier,
) {
    var pointed by remember { mutableStateOf<String?>(null) }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val ringColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurface
    val (flying, parked) = ships.partition { it.nav.isInTransit }
    val flights = flying.map { it to flightProgress(it, clock) }
    val density = LocalDensity.current

    val camera = remember { MapCamera() }
    val time = LocalTime.current
    val looks =
        remember(system, waypoints) {
            system.waypoints.associate {
                it.symbol to
                    lookOf(it.symbol, WaypointKind.of(it.type), waypoints[it.symbol])
            }
        }

    SpaceMap(camera, modifier) { size ->
        val scale = with(density) { (size.minDimension / 2 / FULL_SIZE.toPx()).coerceIn(SMALLEST_SCALE, 1f) }
        val projection =
            remember(system, size, density) {
                with(density) { MapProjection(system.waypoints, size, MAP_MARGIN.toPx(), ORBITAL_DISTANCE.toPx() * scale) }
            }
        val shown = system.waypoints.filter(isShown)

        fun position(waypoint: SystemWaypoint) = camera.view.place(projection.position(waypoint), size)

        LaunchedEffect(selected, projection) {
            val place = system.waypoints.firstOrNull { it.symbol == selected } ?: return@LaunchedEffect
            camera.flyTo(MapView.on(projection.position(place), PLACE_ZOOM, size), FLIGHT_MILLIS)
        }
        Canvas(Modifier.fillMaxSize()) {
            val view = camera.view
            val bodies = scale * view.bodyScale
            val now = time.floatValue
            val sun = view.place(projection.center, size)
            projection.orbits.forEach { ring ->
                val orbit = Size(projection.reach.width * 2 * ring, projection.reach.height * 2 * ring) * view.zoom
                drawOval(ringColor, sun - Offset(orbit.width / 2, orbit.height / 2), orbit, style = Stroke(1.dp.toPx()))
            }
            drawSun(starColor(system.type), sun, STAR.toPx() * bodies, now)
            system.waypoints.forEach { waypoint ->
                val alpha = if (waypoint in shown) 1f else DIMMED
                with(WaypointKind.of(waypoint.type)) {
                    drawBody(position(waypoint), looks.getValue(waypoint.symbol), sun, bodies, now, alpha)
                }
            }
            val taken =
                system.waypoints.mapTo(mutableListOf(Rect(sun, STAR.toPx() * bodies))) {
                    Rect(position(it), WaypointKind.of(it.type).radius.toPx() * bodies)
                }

            fun label(
                text: String,
                color: Color,
                anchor: Offset,
                distance: Float,
            ) {
                val layout = measurer.measure(text, labelStyle)
                val place = labelPlace(anchor, layout.size.toSize(), distance, taken) ?: return
                taken += place
                drawText(layout, color, place.topLeft)
            }

            parked.groupBy { it.nav.waypointSymbol }.forEach { (symbol, group) ->
                val waypoint = system.waypoints.firstOrNull { it.symbol == symbol } ?: return@forEach
                val above = WaypointKind.of(waypoint.type).radius.toPx() * bodies + SHIP.toPx() * 1.5f
                val anchor = position(waypoint) - Offset(0f, above)
                drawShip(anchor, Offset(0f, 1f))
                taken += Rect(anchor, SHIP.toPx())
                label(group.singleOrNull()?.symbol ?: tr("Ships: {0}", group.size), Accent.yellow, anchor, SHIP.toPx() + 2.dp.toPx())
            }
            flights.forEach { (ship, progress) ->
                val target = system.waypoints.firstOrNull { it.symbol == ship.nav.route.destination.symbol } ?: return@forEach
                val origin =
                    system.waypoints.firstOrNull {
                        it.symbol ==
                            ship.nav.route.origin
                                ?.symbol
                    }
                val to = position(target)
                val from = origin?.let(::position) ?: to
                val dash = 6.dp.toPx()
                val dashes = PathEffect.dashPathEffect(floatArrayOf(dash, dash), -(now * DASH_SPEED.dp.toPx()) % (dash * 2))
                drawLine(Accent.magenta, from, to, 2.dp.toPx(), pathEffect = dashes)
                val anchor = from + (to - from) * progress
                val way = (to - from) / (to - from).getDistance().coerceAtLeast(1f)
                val trail = way * minOf(SHIP.toPx() * TRAIL * (1f + 0.08f * sin(now * 9f)), (anchor - from).getDistance())
                drawTrail(anchor, anchor - trail, SHIP.toPx() * 1.3f)
                drawShip(anchor, if (from == to) Offset(0f, 1f) else way)
                label(ship.symbol, Accent.yellow, anchor, SHIP.toPx() + 2.dp.toPx())
            }
            shown.filter { it.orbits == null && WaypointKind.of(it.type).isLandmark }.forEach { waypoint ->
                val distance = WaypointKind.of(waypoint.type).radius.toPx() * bodies + Spacing.tiny.toPx()
                label(shortSymbol(waypoint.symbol), labelColor, position(waypoint), distance)
            }
        }
        shown.sortedBy { WaypointKind.of(it.type).isLandmark }.forEach { waypoint ->
            key(waypoint.symbol) {
                MapNode(
                    { position(waypoint) },
                    "${readable(waypoint.type)} ${shortSymbol(waypoint.symbol)}",
                    waypoint.symbol == selected,
                    onPoint = {
                        if (it) {
                            pointed = waypoint.symbol
                        } else if (pointed == waypoint.symbol) {
                            pointed = null
                        }
                    },
                    onClick = { onSelect(waypoint.symbol) },
                    reach = { WaypointKind.of(waypoint.type).radius.toPx() * scale * camera.view.bodyScale },
                )
            }
        }
        shown.firstOrNull { it.symbol == pointed }?.let { waypoint ->
            Callout({ position(waypoint) }, size) {
                Text("${readable(waypoint.type)} ${shortSymbol(waypoint.symbol)}", style = MaterialTheme.typography.titleMedium)
                val services = placeServices(WaypointKind.of(waypoint.type), waypoints[waypoint.symbol])
                if (services.isEmpty()) Note(tr("Nothing to do here."))
                services.forEach { Text(it.title, color = MaterialTheme.colorScheme.primary) }
                parked.filter { it.nav.waypointSymbol == waypoint.symbol }.forEach { StatusTag(it.symbol, Accent.green) }
            }
        }
    }
}

@Composable
private fun flightProgress(
    ship: Ship,
    clock: Clock,
): Float {
    val now = ship.nav.route.arrival - rememberRemaining(ship.nav.route.arrival, clock)
    return ship.nav.route
        .progress(now)
        ?.coerceIn(0f, 1f) ?: 1f
}

private fun DrawScope.drawShip(
    center: Offset,
    way: Offset,
) {
    val side = SHIP.toPx()
    val aside = Offset(-way.y, way.x)
    val path =
        Path().apply {
            listOf(way, aside - way * 0.7f, -way * 0.2f, -aside - way * 0.7f).forEachIndexed { index, corner ->
                val point = center + corner * side
                if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
            close()
        }
    drawPath(path, Color.Black, style = Stroke(3.dp.toPx()))
    drawPath(path, Accent.yellow)
}
