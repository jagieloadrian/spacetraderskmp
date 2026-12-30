package com.anjo.spacetraders.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Trait
import com.anjo.spacetraders.api.Waypoint

private val LINE = 2.dp
private val STONE = Color(0xFF9A92B8)

enum class WaypointKind(
    val color: Color,
    val radius: Dp,
    val isLandmark: Boolean,
    private vararg val types: String,
) {
    PLANET(Accent.blue, 14.dp, true, "PLANET"),
    GAS_GIANT(Accent.magenta, 19.dp, true, "GAS_GIANT"),
    MOON(Color(0xFFD8D2EE), 5.dp, false, "MOON"),
    STATION(Accent.orange, 7.dp, true, "ORBITAL_STATION", "ASTEROID_BASE"),
    FUEL_STATION(Accent.green, 7.dp, true, "FUEL_STATION"),
    JUMP_GATE(Accent.yellow, 11.dp, true, "JUMP_GATE"),
    ASTEROID(STONE, 4.dp, false, "ASTEROID", "ENGINEERED_ASTEROID", "ASTEROID_FIELD"),
    OTHER(STONE, 8.dp, false),
    ;

    val isMined get() = this == ASTEROID

    fun DrawScope.drawBody(
        center: Offset,
        color: Color,
        light: Offset,
        scale: Float,
    ) {
        val reach = radius.toPx() * scale
        when (this@WaypointKind) {
            PLANET, MOON -> {
                drawSphere(center, reach, color, light)
            }

            GAS_GIANT -> {
                drawSphere(center, reach, color, light)
                rotate(-20f, center) {
                    val ring = Size(reach * 3.4f, reach)
                    drawOval(color.copy(alpha = 0.7f), center - Offset(ring.width / 2, ring.height / 2), ring, style = Stroke(LINE.toPx()))
                }
            }

            STATION, FUEL_STATION -> {
                rotate(45f, center) {
                    drawRect(color, center - Offset(reach, reach), Size(reach * 2, reach * 2), style = Stroke(LINE.toPx()))
                    drawRect(color, center - Offset(reach, reach) / 2f, Size(reach, reach))
                }
            }

            JUMP_GATE, OTHER -> {
                drawCircle(color, reach, center, style = Stroke(LINE.toPx() * 1.5f))
                drawCircle(color.copy(alpha = 0.25f), reach, center)
            }

            ASTEROID -> {
                drawSphere(center, reach, color, light)
            }
        }
    }

    private fun DrawScope.drawSphere(
        center: Offset,
        radius: Float,
        color: Color,
        light: Offset,
    ) {
        val away = light - center
        val length = away.getDistance().coerceAtLeast(1f)
        val brush =
            Brush.radialGradient(
                listOf(lerp(color, Color.White, 0.5f), color, lerp(color, Color.Black, 0.75f)),
                center + away * (radius * 0.6f / length),
                radius * 1.6f,
            )
        drawCircle(brush, radius, center)
    }

    companion object {
        fun of(type: String) = entries.firstOrNull { type in it.types } ?: OTHER
    }
}

private val CLIMATES =
    mapOf(
        "OCEAN" to Accent.blue,
        "TEMPERATE" to Color(0xFF6FCF97),
        "JUNGLE" to Accent.green,
        "SWAMP" to Color(0xFF8AA35B),
        "VOLCANIC" to Accent.red,
        "MAGMA_SEAS" to Accent.red,
        "FROZEN" to Color(0xFFCDEBFF),
        "BARREN" to Color(0xFFC9A27A),
        "ROCKY" to Color(0xFFB08D7A),
        "DRY_SEABEDS" to Color(0xFFE0BC7E),
        "RADIOACTIVE" to Color(0xFFC6F04D),
    )

fun bodyColor(
    kind: WaypointKind,
    waypoint: Waypoint?,
) = waypoint
    ?.takeIf { kind == WaypointKind.PLANET }
    ?.traits
    ?.firstNotNullOfOrNull { CLIMATES[it.symbol] } ?: kind.color

data class PlaceService(
    val title: String,
    val text: String,
)

fun placeServices(
    kind: WaypointKind,
    waypoint: Waypoint?,
) = listOfNotNull(
    PlaceService(tr("Market"), tr("Buy and sell goods, refuel.")).takeIf { waypoint?.hasTrait(Trait.MARKETPLACE) == true },
    PlaceService(tr("Shipyard"), tr("Buy ships and change their equipment.")).takeIf { waypoint?.hasTrait(Trait.SHIPYARD) == true },
    PlaceService(tr("Mining"), tr("Extract ore with a ship that has a mining laser.")).takeIf { kind.isMined },
    PlaceService(tr("Gas"), tr("Siphon gas with a ship that has a gas siphon.")).takeIf { kind == WaypointKind.GAS_GIANT },
    PlaceService(tr("Jump gate"), tr("Jump to other star systems.")).takeIf { kind == WaypointKind.JUMP_GATE },
    PlaceService(tr("Construction site"), tr("Deliver materials to finish it.")).takeIf { waypoint?.isUnderConstruction == true },
)

fun starColor(type: String) =
    when (type) {
        "RED_STAR" -> Accent.red
        "ORANGE_STAR" -> Accent.orange
        "BLUE_STAR", "NEUTRON_STAR" -> Accent.blue
        "WHITE_DWARF" -> Color.White
        "BLACK_HOLE", "HYPERGIANT", "NEBULA" -> Accent.magenta
        else -> Accent.yellow
    }
