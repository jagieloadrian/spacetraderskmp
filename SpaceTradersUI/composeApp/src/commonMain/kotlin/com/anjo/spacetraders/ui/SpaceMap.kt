package com.anjo.spacetraders.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val NODE = 36.dp
private val RETICLE_DISTANCE = 6.dp
private val CALLOUT_WIDTH = 260.dp
private val CALLOUT_DISTANCE = 24.dp
const val FLIGHT_MILLIS = 650
private const val WHEEL_FACTOR = 1.15f
private const val BUTTON_FACTOR = 1.6f
private const val PING_MILLIS = 900
private const val RETICLE_SPEED = 30f
private const val RETICLE_PARTS = 4
private const val RETICLE_ARC = 48f

@Composable
fun SpaceMap(
    camera: MapCamera,
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.(Size) -> Unit,
) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(camera) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.first()
                        if (event.type == PointerEventType.Scroll && change.scrollDelta.y != 0f) {
                            val factor = if (change.scrollDelta.y < 0) WHEEL_FACTOR else 1 / WHEEL_FACTOR
                            camera.view = camera.view.zoomedAt(change.position, factor, size.toSize())
                            change.consume()
                        }
                    }
                }
            }.pointerInput(camera) {
                detectDragGestures { change, distance ->
                    change.consume()
                    camera.view = camera.view.dragged(distance, size.toSize())
                }
            },
    ) {
        val size = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        content(size)

        fun zoom(factor: Float) {
            scope.launch { camera.flyTo(camera.view.zoomedAt(size.center, factor, size), FLIGHT_MILLIS) }
        }
        val isClose by remember { derivedStateOf { camera.view.zoom > 1f } }
        Box(Modifier.align(Alignment.BottomStart).padding(Spacing.medium)) {
            ActionRow {
                FilledTonalButton(onClick = { zoom(BUTTON_FACTOR) }) { Sign("+", tr("Zoom in")) }
                if (isClose) {
                    FilledTonalButton(onClick = { zoom(1 / BUTTON_FACTOR) }) { Sign("−", tr("Zoom out")) }
                    FilledTonalButton(onClick = { scope.launch { camera.flyTo(MapView(), FLIGHT_MILLIS) } }) {
                        Text(tr("Show the whole map"))
                    }
                }
            }
        }
    }
}

@Composable
private fun Sign(
    sign: String,
    description: String,
) = Text(sign, Modifier.clearAndSetSemantics { contentDescription = description })

@Composable
fun MapNode(
    position: () -> Offset,
    description: String,
    selected: Boolean,
    onPoint: (Boolean) -> Unit,
    onClick: () -> Unit,
    reach: Density.() -> Float = { 0f },
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val time = LocalTime.current
    val ping = remember { Animatable(1f) }
    LaunchedEffect(hovered, focused) { onPoint(hovered || focused) }
    LaunchedEffect(selected) {
        if (selected && effectsOn) {
            ping.snapTo(0f)
            ping.animateTo(1f, tween(PING_MILLIS))
        }
    }
    val ring =
        when {
            selected -> MaterialTheme.colorScheme.primary
            hovered || focused -> MaterialTheme.colorScheme.onSurface
            else -> null
        }
    Box(
        Modifier
            .layout { measurable, _ ->
                val side = maxOf(NODE.toPx(), (reach() + RETICLE_DISTANCE.toPx()) * 2).roundToInt()
                val node = measurable.measure(Constraints.fixed(side, side))
                val place = position()
                layout(side, side) { node.place((place.x - side / 2f).roundToInt(), (place.y - side / 2f).roundToInt()) }
            }.drawBehind {
                if (ring != null) drawReticle(ring, time.floatValue * RETICLE_SPEED)
                if (ping.value < 1f) {
                    drawCircle(Accent.yellow, size.width * (0.5f + 2.5f * ping.value), alpha = 1f - ping.value, style = Stroke(2.dp.toPx()))
                }
            }.hoverable(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                this.selected = selected
            },
    )
}

private fun DrawScope.drawReticle(
    color: Color,
    turn: Float,
) = repeat(RETICLE_PARTS) {
    val start = turn + it * 360f / RETICLE_PARTS
    drawArc(color, start, RETICLE_ARC, useCenter = false, style = Stroke(2.5.dp.toPx()))
}

@Composable
fun Callout(
    place: () -> Offset,
    bounds: Size,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .layout { measurable, constraints ->
                val box = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(box.width, box.height) {
                    val corner = calloutCorner(place(), Size(box.width.toFloat(), box.height.toFloat()), bounds, CALLOUT_DISTANCE.toPx())
                    box.place(corner.x.roundToInt(), corner.y.roundToInt(), 1f)
                }
            }.widthIn(max = CALLOUT_WIDTH)
            .panel(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.tiny),
        content = content,
    )
}

fun calloutCorner(
    anchor: Offset,
    box: Size,
    bounds: Size,
    gap: Float,
): Offset {
    val across = (anchor.x - box.width / 2).coerceIn(0f, (bounds.width - box.width).coerceAtLeast(0f))
    val down = (anchor.y - box.height / 2).coerceIn(0f, (bounds.height - box.height).coerceAtLeast(0f))
    return when {
        anchor.x + gap + box.width <= bounds.width -> Offset(anchor.x + gap, down)
        anchor.x - gap - box.width >= 0f -> Offset(anchor.x - gap - box.width, down)
        anchor.y + gap + box.height <= bounds.height -> Offset(across, anchor.y + gap)
        else -> Offset(across, (anchor.y - gap - box.height).coerceAtLeast(0f))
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
