package com.anjo.spacetraders.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.Waypoint
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration

private val STAGE_HEIGHT = 240.dp
private val HOLOGRAM = 88.dp
private const val STREAKS = 70
private const val HOLOGRAM_TURN = 0.5f
private const val SHIP_YAW = 1.05f
private const val SHIP_PITCH = 0.38f
private const val DRAG_TURN = 0.008f
private const val LISTED_SHIPS = 4

private class Streak(
    random: Random,
) {
    val start = random.nextFloat()
    val height = random.nextFloat()
    val speed = 0.5f + random.nextFloat() * 1.3f
}

@Composable
private fun Stage(
    title: String,
    text: String,
    onTurn: (Float) -> Unit,
    modifier: Modifier = Modifier,
    draw: DrawScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = STAGE_HEIGHT)
            .reveal()
            .clip(PanelShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, PanelShape)
            .pointerInput(Unit) { detectHorizontalDragGestures { _, distance -> onTurn(distance * DRAG_TURN) } },
    ) {
        Canvas(Modifier.matchParentSize()) { draw() }
        StageCaption(title, text)
    }
}

@Composable
private fun BoxScope.StageCaption(
    title: String,
    text: String,
) {
    val shade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .background(shade)
            .padding(Spacing.medium),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (text.isNotEmpty()) Note(text)
    }
}

@Composable
fun ShipStage(
    ship: Ship,
    clock: Clock,
    modifier: Modifier = Modifier,
) {
    val time = LocalTime.current
    var turn by remember { mutableFloatStateOf(0f) }
    val model = Spacecraft.of(ship.frame.symbol)
    val place = ship.nav.route.destination
    val kind = WaypointKind.of(place.type)
    val look = lookOf(place.symbol, kind, null)
    val streaks = remember { Random(3).let { random -> List(STREAKS) { Streak(random) } } }
    val works =
        kind.isMined && !ship.nav.isInTransit && ship.cooldown.expiration?.let { rememberRemaining(it, clock) > Duration.ZERO } == true
    val frame = nameOf(ship.frame.symbol, ship.frame.name).removePrefix("Frame ").replaceFirstChar(Char::uppercase)
    Stage(ship.symbol, frame, { turn += it }, modifier) {
        val now = time.floatValue
        val reach = minOf(size.height * 0.42f, size.width * 0.17f)
        val middle = Offset(size.width * 0.33f, size.height * (0.42f + 0.012f * sin(now * 0.9f)))
        val yaw = SHIP_YAW + turn + 0.12f * sin(now * 0.35f)
        if (ship.nav.isInTransit) {
            drawStreaks(streaks, now)
            drawSpacecraft(model, middle, reach, yaw, SHIP_PITCH, thrust = 1.1f + 0.08f * sin(now * 13f))
        } else {
            val body = Offset(size.width * 0.9f, size.height * 0.62f)
            drawPlace(kind, look, body, size.height * 0.5f, now)
            if (works) drawLaser(middle + noseOf(yaw, SHIP_PITCH) * reach, body - Offset(size.height * 0.33f, 0f), now)
            drawSpacecraft(model, middle, reach, yaw, SHIP_PITCH)
        }
    }
}

@Composable
fun PlaceStage(
    waypoint: Waypoint,
    ships: List<Ship>,
    modifier: Modifier = Modifier,
) {
    val time = LocalTime.current
    var turn by remember { mutableFloatStateOf(0f) }
    val kind = WaypointKind.of(waypoint.type)
    val look = lookOf(waypoint.symbol, kind, waypoint)
    val models = ships.take(LISTED_SHIPS).map { Spacecraft.of(it.frame.symbol) }
    Stage(readable(waypoint.type), waypoint.symbol, { turn += it }, modifier) {
        val now = time.floatValue + turn * 10f
        val middle = Offset(size.width * 0.62f, size.height * 0.5f)
        val radius = size.height * 0.36f
        val orbits =
            models.mapIndexed { index, model ->
                val angle = now * 0.25f + index * 1.4f
                Triple(model, angle, middle + Offset(cos(angle) * radius * 1.9f, -sin(angle) * radius * 0.45f))
            }
        val (behind, before) = orbits.partition { (_, angle) -> sin(angle) > 0 }
        behind.forEach { (model, angle, place) -> drawSpacecraft(model, place, radius * 0.16f, angle, 0.25f) }
        drawPlace(kind, look, middle, radius, now)
        before.forEach { (model, angle, place) -> drawSpacecraft(model, place, radius * 0.2f, angle, 0.25f) }
    }
}

@Composable
fun Hologram(
    model: Spacecraft,
    color: Color,
    description: String,
    modifier: Modifier = Modifier,
) {
    val time = LocalTime.current
    Canvas(modifier.size(HOLOGRAM).semantics { contentDescription = description }) {
        val middle = Offset(size.width / 2, size.height * 0.45f)
        drawHologramBase(Offset(size.width / 2, size.height * 0.85f), size.width * 0.42f, color)
        drawSpacecraft(model, middle, size.minDimension * 0.36f, 0.8f + time.floatValue * HOLOGRAM_TURN, SHIP_PITCH, color, hologram = true)
    }
}

private fun DrawScope.drawPlace(
    kind: WaypointKind,
    look: Look,
    center: Offset,
    radius: Float,
    time: Float,
) = when (kind) {
    WaypointKind.STATION, WaypointKind.FUEL_STATION -> {
        drawSpacecraft(Spacecraft.STATION, center, radius * 0.9f, time * 0.15f + 0.6f, 0.35f, look.base)
    }

    WaypointKind.JUMP_GATE, WaypointKind.OTHER -> {
        drawGate(Accent.blue, center, radius * 0.7f, time, 0.6f)
        drawSpacecraft(Spacecraft.GATE, center, radius * 0.9f, 0.45f + 0.1f * sin(time * 0.2f), 0.2f, look.base)
    }

    else -> {
        drawPlanet(look, center, radius, Offset(-0.7f, -0.6f), time)
    }
}

private fun DrawScope.drawStreaks(
    streaks: List<Streak>,
    time: Float,
) = streaks.forEach { streak ->
    val length = size.width * 0.12f * streak.speed
    val head = (1f - (streak.start + time * streak.speed * 0.7f) % 1f) * (size.width + length) - length
    val y = streak.height * size.height
    val light = Color.White.copy(alpha = 0.25f + 0.3f * streak.speed)
    drawLine(
        Brush.horizontalGradient(listOf(light, Color.Transparent), head, head + length),
        Offset(head, y),
        Offset(head + length, y),
        1.5.dp.toPx(),
    )
}

private fun DrawScope.drawLaser(
    from: Offset,
    to: Offset,
    time: Float,
) {
    val power = 0.7f + 0.3f * sin(time * 21f)
    drawLine(Accent.red.copy(alpha = 0.35f * power), from, to, 9.dp.toPx())
    drawLine(Color.White.copy(alpha = power), from, to, 2.dp.toPx())
    drawStar(to, 9.dp.toPx() * power, Accent.orange)
}
