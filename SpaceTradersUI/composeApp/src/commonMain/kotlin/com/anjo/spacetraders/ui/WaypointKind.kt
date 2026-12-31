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
    PLANET(Accent.blue, 17.dp, true, "PLANET"),
    GAS_GIANT(Accent.magenta, 19.dp, true, "GAS_GIANT"),
    MOON(Color(0xFFD8D2EE), 6.dp, false, "MOON"),
    STATION(Accent.orange, 7.dp, true, "ORBITAL_STATION", "ASTEROID_BASE"),
    FUEL_STATION(Accent.green, 7.dp, true, "FUEL_STATION"),
    JUMP_GATE(Accent.yellow, 11.dp, true, "JUMP_GATE"),
    ASTEROID(STONE, 5.dp, false, "ASTEROID", "ENGINEERED_ASTEROID", "ASTEROID_FIELD"),
    OTHER(STONE, 8.dp, false),
    ;

    val isMined get() = this == ASTEROID

    fun DrawScope.drawBody(
        center: Offset,
        look: Look,
        light: Offset,
        scale: Float,
        time: Float,
        alpha: Float,
    ) {
        val reach = radius.toPx() * scale
        when (this@WaypointKind) {
            STATION, FUEL_STATION -> drawStation(color, center, reach, alpha)
            JUMP_GATE, OTHER -> drawGate(color, center, reach, time, alpha)
            else -> drawPlanet(look, center, reach, light - center, time, alpha)
        }
    }

    companion object {
        fun of(type: String) = entries.firstOrNull { type in it.types } ?: OTHER
    }
}

internal val CLIMATES =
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
