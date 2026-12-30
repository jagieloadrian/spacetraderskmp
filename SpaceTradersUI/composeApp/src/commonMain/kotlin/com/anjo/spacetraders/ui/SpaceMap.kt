package com.anjo.spacetraders.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.random.Random

private val NODE = 36.dp
private val CALLOUT_WIDTH = 260.dp
private val CALLOUT_DISTANCE = 24.dp
private const val BACKGROUND_STARS = 220

private class BackgroundStar(
    random: Random,
) {
    val x = random.nextFloat()
    val y = random.nextFloat()
    val radius = 0.5f + random.nextFloat()
    val alpha = 0.15f + random.nextFloat() * 0.6f
}

@Composable
fun SpaceMap(
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.(Size) -> Unit,
) {
    val stars = remember { Random(1).let { random -> List(BACKGROUND_STARS) { BackgroundStar(random) } } }
    BoxWithConstraints(
        modifier.fillMaxSize().clipToBounds().drawBehind {
            stars.forEach { drawCircle(Color.White, it.radius.dp.toPx(), Offset(it.x * size.width, it.y * size.height), it.alpha) }
        },
    ) {
        content(Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()))
    }
}

@Composable
fun MapNode(
    position: Offset,
    description: String,
    selected: Boolean,
    onPoint: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    LaunchedEffect(hovered, focused) { onPoint(hovered || focused) }
    val ring =
        when {
            selected -> MaterialTheme.colorScheme.primary
            hovered || focused -> Color.White
            else -> Color.Transparent
        }
    Box(
        Modifier
            .offset { IntOffset((position.x - NODE.toPx() / 2).roundToInt(), (position.y - NODE.toPx() / 2).roundToInt()) }
            .size(NODE)
            .border(2.dp, ring, CircleShape)
            .hoverable(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                this.selected = selected
            },
    )
}

@Composable
fun Callout(
    anchor: Offset,
    bounds: Size,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Spacing.small)
    Column(
        Modifier
            .layout { measurable, constraints ->
                val box = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(box.width, box.height) {
                    val gap = CALLOUT_DISTANCE.toPx()
                    val right = anchor.x + gap
                    val x = if (right + box.width <= bounds.width) right else anchor.x - gap - box.width
                    val y = (anchor.y - box.height / 2).coerceIn(0f, (bounds.height - box.height).coerceAtLeast(0f))
                    box.place(x.coerceAtLeast(0f).roundToInt(), y.roundToInt(), 1f)
                }
            }.widthIn(max = CALLOUT_WIDTH)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.tiny),
        content = content,
    )
}

fun DrawScope.drawStar(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float = 1f,
) {
    val glow = Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), center, radius * 3.5f)
    drawCircle(glow, radius * 3.5f, center, alpha)
    drawCircle(Brush.radialGradient(listOf(Color.White, color), center, radius), radius, center, alpha)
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
