package com.anjo.spacetraders.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Waypoint
import kotlin.math.roundToInt

private const val PLANET_REACH = 1.35f
private const val RING_REACH = 2.1f
private const val MAX_STILL_PIXELS = 8_000_000
private const val STAR_REACH = 4f
private const val RING_TILT = -20f
private const val SEEDS = 97

enum class Surface {
    ROCK,
    GAS,
    WATER,
    LAVA,
    ASTEROID,
}

data class Look(
    val base: Color,
    val second: Color,
    val surface: Surface,
    val seed: Float,
)

private val WATER = setOf("OCEAN", "TEMPERATE", "JUNGLE", "SWAMP", "FROZEN")
private val LAVA = setOf("VOLCANIC", "MAGMA_SEAS")
private val LANDS =
    mapOf(
        "OCEAN" to Color(0xFF7FB98A),
        "FROZEN" to Color(0xFFE6F4FF),
        "SWAMP" to Color(0xFF6E7F46),
        "JUNGLE" to Color(0xFF2F8F4E),
    )

fun lookOf(
    symbol: String,
    kind: WaypointKind,
    waypoint: Waypoint?,
): Look {
    val seed = (symbol.hashCode().mod(SEEDS)).toFloat()
    val climate = waypoint?.traits?.firstOrNull { it.symbol in CLIMATES }?.symbol
    val base = bodyColor(kind, waypoint)
    return when {
        kind == WaypointKind.GAS_GIANT -> Look(base, lerp(Color(0xFF5A2BB8), Accent.orange, seed % 5 / 5), Surface.GAS, seed)
        kind == WaypointKind.ASTEROID -> Look(base, base, Surface.ASTEROID, seed)
        kind == WaypointKind.MOON -> Look(base, base, Surface.ROCK, seed)
        climate in LAVA -> Look(base, base, Surface.LAVA, seed)
        climate == null || climate in WATER -> Look(LANDS[climate] ?: Color(0xFF8FC37A), Color(0xFFC2A36B), Surface.WATER, seed)
        else -> Look(base, base, Surface.ROCK, seed)
    }
}

class StillImages(
    private val maxPixels: Int,
) {
    private val images = mutableMapOf<Any, ImageBitmap>()
    private var pixels = 0

    fun getOrDraw(
        key: Any,
        draw: () -> ImageBitmap,
    ): ImageBitmap {
        images[key]?.let { return it }
        val image = draw()
        val size = image.width * image.height
        if (pixels + size > maxPixels) {
            images.clear()
            pixels = 0
        }
        pixels += size
        images[key] = image
        return image
    }
}

private val stills = StillImages(MAX_STILL_PIXELS)

private fun DrawScope.drawOnceWhenStill(
    key: Any,
    center: Offset,
    reach: Float,
    alpha: Float,
    draw: DrawScope.(Offset) -> Unit,
) {
    val middle = Offset(reach, reach)
    if (effectsOn && alpha == 1f) return draw(center)
    val image =
        stills.getOrDraw(key) {
            val side = (reach * 2).roundToInt().coerceAtLeast(1)
            ImageBitmap(side, side).also {
                CanvasDrawScope().draw(this, layoutDirection, Canvas(it), Size(reach * 2, reach * 2)) { draw(middle) }
            }
        }
    drawImage(image, center - middle, alpha)
}

fun DrawScope.drawPlanet(
    look: Look,
    center: Offset,
    radius: Float,
    light: Offset,
    time: Float,
    alpha: Float = 1f,
) = drawOnceWhenStill(listOf(look, radius, light), center, radius * RING_REACH, alpha) { drawPlanetNow(look, it, radius, light, time) }

private fun DrawScope.drawPlanetNow(
    look: Look,
    center: Offset,
    radius: Float,
    light: Offset,
    time: Float,
) {
    val ringed = look.surface == Surface.GAS
    if (ringed) drawRing(look, center, radius, behind = true)
    val shader =
        PlanetProgram.shader(
            mapOf(
                "center" to center.values(),
                "radius" to floatArrayOf(radius),
                "base" to look.base.values(),
                "second" to look.second.values(),
                "light" to floatArrayOf(light.x, light.y, 0.45f * light.getDistance().coerceAtLeast(0.001f)),
                "time" to floatArrayOf(time),
                "seed" to floatArrayOf(look.seed),
                "surface" to floatArrayOf(look.surface.ordinal.toFloat()),
            ),
        )
    drawCircle(ShaderBrush(shader), radius * PLANET_REACH, center)
    if (ringed) drawRing(look, center, radius, behind = false)
}

private fun DrawScope.drawRing(
    look: Look,
    center: Offset,
    radius: Float,
    behind: Boolean,
) = rotate(RING_TILT, center) {
    listOf(1.55f to 0.5f, 1.75f to 0.9f, 1.95f to 0.35f).forEach { (reach, strength) ->
        val ring = Size(radius * 2 * reach, radius * 0.55f * reach)
        drawArc(
            lerp(look.base, Color.White, 0.35f),
            if (behind) 180f else 0f,
            180f,
            useCenter = false,
            center - Offset(ring.width / 2, ring.height / 2),
            ring,
            strength * (if (behind) 0.5f else 0.8f),
            Stroke(radius * 0.13f),
        )
    }
}

fun DrawScope.drawSun(
    color: Color,
    center: Offset,
    radius: Float,
    time: Float,
) = drawOnceWhenStill(listOf(color, radius), center, radius * STAR_REACH, 1f) { drawSunNow(color, it, radius, time) }

private fun DrawScope.drawSunNow(
    color: Color,
    center: Offset,
    radius: Float,
    time: Float,
) {
    val shader =
        StarProgram.shader(
            mapOf(
                "center" to center.values(),
                "radius" to floatArrayOf(radius),
                "base" to color.values(),
                "time" to floatArrayOf(time),
            ),
        )
    drawCircle(ShaderBrush(shader), radius * STAR_REACH, center)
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

fun DrawScope.drawStation(
    color: Color,
    center: Offset,
    reach: Float,
    alpha: Float,
) = rotate(45f, center) {
    drawRect(color, center - Offset(reach, reach), Size(reach * 2, reach * 2), alpha, Stroke(2.dp.toPx()))
    drawRect(color, center - Offset(reach, reach) / 2f, Size(reach, reach), alpha)
}

fun DrawScope.drawGate(
    color: Color,
    center: Offset,
    reach: Float,
    time: Float,
    alpha: Float,
) {
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.7f), color.copy(alpha = 0.05f)), center, reach), reach, center, alpha)
    repeat(3) {
        val start = time * 40f + it * 120f
        drawArc(
            color,
            start,
            90f,
            useCenter = false,
            center - Offset(reach, reach),
            Size(reach * 2, reach * 2),
            alpha,
            Stroke(3.dp.toPx()),
        )
    }
}

private fun Offset.values() = floatArrayOf(x, y)

private fun Color.values() = floatArrayOf(red, green, blue)
