package com.anjo.spacetraders.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val MARKER_SIZE = 24.dp
private val LINE = 2.dp

private enum class Shape { DISC, RINGED_DISC, SQUARE, RING }

enum class WaypointKind(
    val label: String,
    val color: Color,
    private val radius: Dp,
    private val shape: Shape,
    val isLandmark: Boolean,
    private vararg val types: String,
) {
    PLANET("Planet", Accent.blue, 7.dp, Shape.DISC, true, "PLANET"),
    GAS_GIANT("Gas giant", Accent.magenta, 7.dp, Shape.RINGED_DISC, true, "GAS_GIANT"),
    MOON("Moon", Color(0xFFD8D2EE), 4.dp, Shape.DISC, false, "MOON"),
    STATION("Station", Accent.orange, 5.dp, Shape.SQUARE, true, "ORBITAL_STATION", "ASTEROID_BASE"),
    FUEL_STATION("Fuel station", Accent.green, 5.dp, Shape.SQUARE, true, "FUEL_STATION"),
    JUMP_GATE("Jump gate", Accent.yellow, 6.dp, Shape.RING, true, "JUMP_GATE"),
    ASTEROID("Asteroid", Color(0xFF9A92B8), 3.dp, Shape.DISC, false, "ASTEROID", "ENGINEERED_ASTEROID", "ASTEROID_FIELD"),
    OTHER("Other", Color(0xFF9A92B8), 5.dp, Shape.RING, false),
    ;

    fun DrawScope.drawMarker(
        center: Offset,
        color: Color = this@WaypointKind.color,
    ) {
        val reach = radius.toPx()
        when (shape) {
            Shape.DISC -> {
                drawCircle(color, reach, center)
            }

            Shape.RINGED_DISC -> {
                drawCircle(color, reach, center)
                drawLine(color, center - Offset(reach * 1.6f, -reach / 2), center + Offset(reach * 1.6f, -reach / 2), LINE.toPx())
            }

            Shape.SQUARE -> {
                drawRect(color, center - Offset(reach, reach), Size(reach * 2, reach * 2))
            }

            Shape.RING -> {
                drawCircle(color, reach, center, style = Stroke(LINE.toPx()))
            }
        }
    }

    companion object {
        fun of(type: String) = entries.firstOrNull { type in it.types } ?: OTHER
    }
}

@Composable
fun WaypointMarker(kind: WaypointKind) {
    Canvas(Modifier.size(MARKER_SIZE)) { with(kind) { drawMarker(center) } }
}

fun starColor(type: String) =
    when (type) {
        "RED_STAR" -> Accent.red
        "ORANGE_STAR" -> Accent.orange
        "BLUE_STAR", "NEUTRON_STAR" -> Accent.blue
        "WHITE_DWARF" -> Color.White
        "BLACK_HOLE", "HYPERGIANT", "NEBULA" -> Accent.magenta
        else -> Accent.yellow
    }
