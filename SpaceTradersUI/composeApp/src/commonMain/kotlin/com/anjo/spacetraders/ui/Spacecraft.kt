package com.anjo.spacetraders.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.utils.Constants
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

private const val CAMERA = 5f
private const val NOSE = 1.15f
private const val SIDES = 8
private const val RING_PARTS = 24

data class Point(
    val x: Float,
    val y: Float,
    val z: Float,
) {
    operator fun plus(other: Point) = Point(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Point) = Point(x - other.x, y - other.y, z - other.z)

    operator fun times(factor: Float) = Point(x * factor, y * factor, z * factor)

    fun cross(other: Point) = Point(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)

    fun dot(other: Point) = x * other.x + y * other.y + z * other.z

    fun unit() = this * (1f / sqrt(dot(this)).coerceAtLeast(0.0001f))

    fun turned(
        yaw: Float,
        pitch: Float,
    ): Point {
        val across = x * cos(yaw) + z * sin(yaw)
        val deep = z * cos(yaw) - x * sin(yaw)
        return Point(across, y * cos(pitch) - deep * sin(pitch), y * sin(pitch) + deep * cos(pitch))
    }
}

enum class Tone { HULL, DARK, STRIPE, GLASS, PANEL }

class Face(
    val points: List<Point>,
    val tone: Tone,
    val normal: Point,
    val isFlat: Boolean,
)

private class Rib(
    val z: Float,
    val width: Float,
    val height: Float,
    val y: Float = 0f,
)

private class Builder {
    val faces = mutableListOf<Face>()
    val engines = mutableListOf<Point>()

    fun flat(
        tone: Tone,
        vararg points: Point,
    ) {
        faces += Face(points.toList(), tone, normal(points.toList()), isFlat = true)
    }

    fun mirrored(
        tone: Tone,
        vararg points: Point,
    ) {
        flat(tone, *points)
        flat(tone, *points.map { it.copy(x = -it.x) }.toTypedArray())
    }

    fun loft(
        tone: Tone,
        ribs: List<Rib>,
        x: Float = 0f,
        squareness: Float = 0.7f,
        stripe: Int? = null,
    ) {
        val rings = ribs.map { rib -> List(SIDES) { ringPoint(rib, it, x, squareness) } }
        val middle = Point(x, ribs.map { it.y }.average().toFloat(), ribs.map { it.z }.average().toFloat())
        rings.zipWithNext().forEachIndexed { index, (back, front) ->
            repeat(SIDES) {
                val next = (it + 1) % SIDES
                solid(if (index == stripe) Tone.STRIPE else tone, listOf(back[it], back[next], front[next], front[it]), middle)
            }
        }
        solid(Tone.DARK, rings.first(), middle)
        solid(tone, rings.last(), middle)
    }

    fun box(
        tone: Tone,
        center: Point,
        size: Point,
    ) = loft(
        tone,
        listOf(
            Rib(center.z - size.z / 2, size.x / 2, size.y / 2, center.y),
            Rib(center.z + size.z / 2, size.x / 2, size.y / 2, center.y),
        ),
        center.x,
        squareness = 0.12f,
    )

    fun ring(
        tone: Tone,
        z: Float,
        radius: Float,
        thickness: Float,
        length: Float,
    ) = repeat(RING_PARTS) {
        val from = 2 * PI.toFloat() * it / RING_PARTS
        val to = 2 * PI.toFloat() * (it + 1) / RING_PARTS

        fun at(
            angle: Float,
            reach: Float,
            deep: Float,
        ) = Point(cos(angle) * reach, sin(angle) * reach, deep)
        val shade = if (it % 6 == 0) Tone.STRIPE else tone
        listOf(radius, radius - thickness).forEach { reach ->
            flat(
                shade,
                at(from, reach, z - length / 2),
                at(to, reach, z - length / 2),
                at(to, reach, z + length / 2),
                at(from, reach, z + length / 2),
            )
        }
        val front = z + length / 2
        flat(tone, at(from, radius, front), at(to, radius, front), at(to, radius - thickness, front), at(from, radius - thickness, front))
    }

    private fun ringPoint(
        rib: Rib,
        side: Int,
        x: Float,
        squareness: Float,
    ): Point {
        val angle = 2 * PI.toFloat() * (side + 0.5f) / SIDES

        fun curve(value: Float) = sign(value) * abs(value).pow(squareness)
        return Point(x + rib.width * curve(cos(angle)), rib.y + rib.height * curve(sin(angle)), rib.z)
    }

    private fun solid(
        tone: Tone,
        points: List<Point>,
        middle: Point,
    ) {
        val normal = normal(points)
        val outward = points.reduce(Point::plus) * (1f / points.size) - middle
        faces += Face(points, tone, if (normal.dot(outward) < 0) normal * -1f else normal, isFlat = false)
    }

    private fun normal(points: List<Point>): Point {
        val direct = (points[1] - points[0]).cross(points[2] - points[0])
        return (if (direct.dot(direct) > 0f || points.size < 4) direct else (points[2] - points[0]).cross(points[3] - points[0])).unit()
    }
}

enum class Spacecraft(
    private vararg val names: String,
    private val build: Builder.() -> Unit,
) {
    PROBE("PROBE", "SATELLITE", build = {
        loft(
            Tone.HULL,
            listOf(Rib(-0.4f, 0.1f, 0.1f), Rib(-0.2f, 0.26f, 0.26f), Rib(0.25f, 0.26f, 0.26f), Rib(0.5f, 0.08f, 0.08f)),
            stripe = 1,
        )
        listOf(0.35f, 0.7f).forEach {
            mirrored(
                Tone.PANEL,
                Point(it, 0.02f, -0.3f),
                Point(it + 0.3f, 0.02f, -0.3f),
                Point(it + 0.3f, 0.02f, 0.3f),
                Point(it, 0.02f, 0.3f),
            )
        }
        ring(Tone.HULL, 0.55f, 0.22f, 0.06f, 0.05f)
        engines += Point(0f, 0f, -0.42f)
    }),
    DRONE("DRONE", "MINER", "SURVEYOR", "HOUND", "EXCAVATOR", build = {
        loft(
            Tone.HULL,
            listOf(Rib(-0.6f, 0.22f, 0.2f), Rib(-0.4f, 0.34f, 0.3f), Rib(0.1f, 0.36f, 0.3f), Rib(0.4f, 0.24f, 0.2f)),
            stripe = 1,
        )
        box(Tone.GLASS, Point(0f, 0.12f, 0.42f), Point(0.26f, 0.12f, 0.08f))
        listOf(-1f, 1f).forEach { side ->
            loft(
                Tone.DARK,
                listOf(Rib(-0.55f, 0.1f, 0.1f, -0.1f), Rib(0.25f, 0.12f, 0.12f, -0.1f), Rib(0.9f, 0.03f, 0.03f, -0.1f)),
                side * 0.52f,
            )
            box(Tone.HULL, Point(side * 0.4f, -0.05f, -0.1f), Point(0.24f, 0.1f, 0.2f))
            engines += Point(side * 0.52f, -0.1f, -0.57f)
        }
    }),
    SHUTTLE("SHUTTLE", build = {
        loft(
            Tone.HULL,
            listOf(
                Rib(-0.8f, 0.24f, 0.2f),
                Rib(-0.6f, 0.32f, 0.28f),
                Rib(0.35f, 0.32f, 0.28f),
                Rib(0.7f, 0.2f, 0.16f, -0.06f),
                Rib(0.9f, 0.06f, 0.06f, -0.1f),
            ),
            stripe = 1,
        )
        loft(Tone.GLASS, listOf(Rib(0.3f, 0.2f, 0.12f, 0.18f), Rib(0.68f, 0.12f, 0.03f, 0.08f)))
        mirrored(Tone.HULL, Point(0.3f, -0.1f, 0.05f), Point(0.8f, -0.16f, -0.6f), Point(0.8f, -0.16f, -0.8f), Point(0.3f, -0.1f, -0.65f))
        flat(Tone.STRIPE, Point(0f, 0.24f, -0.35f), Point(0f, 0.6f, -0.75f), Point(0f, 0.6f, -0.9f), Point(0f, 0.2f, -0.75f))
        listOf(-0.14f, 0.14f).forEach { engines += Point(it, 0f, -0.82f) }
    }),
    FREIGHTER("FREIGHTER", "HAULER", "TRANSPORT", "CARRIER", build = {
        box(Tone.DARK, Point(0f, 0f, 0f), Point(0.16f, 0.16f, 1.6f))
        loft(Tone.HULL, listOf(Rib(0.65f, 0.26f, 0.24f), Rib(0.9f, 0.24f, 0.22f), Rib(1.15f, 0.12f, 0.1f, -0.05f)))
        box(Tone.GLASS, Point(0f, 0.2f, 0.85f), Point(0.3f, 0.1f, 0.16f))
        listOf(-0.5f, -0.08f, 0.34f).forEachIndexed { index, z ->
            listOf(-1f, 1f).forEach { side ->
                box(if (index == 1) Tone.STRIPE else Tone.HULL, Point(side * 0.28f, 0f, z), Point(0.36f, 0.42f, 0.36f))
            }
        }
        loft(Tone.HULL, listOf(Rib(-1.15f, 0.34f, 0.2f), Rib(-0.95f, 0.42f, 0.28f), Rib(-0.76f, 0.4f, 0.26f)))
        listOf(-0.24f, 0f, 0.24f).forEach { engines += Point(it, 0f, -1.17f) }
    }),
    INTERCEPTOR("INTERCEPTOR", "FIGHTER", "RACER", build = {
        loft(
            Tone.HULL,
            listOf(Rib(-0.8f, 0.14f, 0.12f), Rib(-0.4f, 0.2f, 0.15f), Rib(0.3f, 0.12f, 0.1f), Rib(1.2f, 0.02f, 0.02f)),
            stripe = 0,
        )
        loft(Tone.GLASS, listOf(Rib(-0.1f, 0.08f, 0.06f, 0.13f), Rib(0.4f, 0.03f, 0.03f, 0.08f)))
        mirrored(Tone.HULL, Point(0.15f, 0f, -0.2f), Point(0.95f, -0.06f, 0.25f), Point(0.95f, -0.06f, 0.1f), Point(0.15f, 0f, -0.75f))
        mirrored(
            Tone.STRIPE,
            Point(0.14f, 0.05f, -0.45f),
            Point(0.36f, 0.42f, -0.85f),
            Point(0.36f, 0.42f, -0.98f),
            Point(0.14f, 0.05f, -0.78f),
        )
        listOf(-0.09f, 0.09f).forEach { engines += Point(it, 0f, -0.82f) }
    }),
    EXPLORER("EXPLORER", build = {
        loft(
            Tone.HULL,
            listOf(Rib(-1f, 0.12f, 0.12f), Rib(-0.7f, 0.2f, 0.18f), Rib(0.5f, 0.17f, 0.15f), Rib(1.1f, 0.03f, 0.03f)),
            stripe = 0,
        )
        loft(Tone.GLASS, listOf(Rib(0.35f, 0.1f, 0.07f, 0.12f), Rib(0.7f, 0.05f, 0.03f, 0.09f)))
        ring(Tone.HULL, -0.1f, 0.78f, 0.12f, 0.24f)
        mirrored(Tone.DARK, Point(0.15f, 0f, 0f), Point(0.7f, 0f, 0f), Point(0.7f, 0f, -0.2f), Point(0.15f, 0f, -0.2f))
        flat(Tone.DARK, Point(0f, 0.15f, 0f), Point(0f, 0.7f, 0f), Point(0f, 0.7f, -0.2f), Point(0f, 0.15f, -0.2f))
        engines += Point(0f, 0f, -1.02f)
    }),
    STATION(build = {
        loft(
            Tone.HULL,
            listOf(Rib(-0.8f, 0.08f, 0.08f), Rib(-0.35f, 0.26f, 0.26f), Rib(0.35f, 0.26f, 0.26f), Rib(0.9f, 0.05f, 0.05f)),
            stripe = 1,
        )
        ring(Tone.HULL, 0f, 1f, 0.16f, 0.26f)
        mirrored(Tone.DARK, Point(0.2f, 0f, 0.06f), Point(0.86f, 0f, 0.06f), Point(0.86f, 0f, -0.06f), Point(0.2f, 0f, -0.06f))
        listOf(-1f, 1f).forEach {
            flat(
                Tone.DARK,
                Point(0f, it * 0.2f, 0.06f),
                Point(0f, it * 0.86f, 0.06f),
                Point(0f, it * 0.86f, -0.06f),
                Point(0f, it * 0.2f, -0.06f),
            )
        }
        mirrored(Tone.PANEL, Point(0.3f, 0f, -0.75f), Point(0.75f, 0f, -0.75f), Point(0.75f, 0f, -0.45f), Point(0.3f, 0f, -0.45f))
    }),
    GATE(build = {
        ring(Tone.HULL, 0f, 1.1f, 0.2f, 0.3f)
        ring(Tone.DARK, 0f, 0.86f, 0.05f, 0.14f)
        listOf(0f, 1.57f, 3.14f, 4.71f).forEach {
            box(Tone.GLASS, Point(cos(it) * 1.12f, sin(it) * 1.12f, 0f), Point(0.2f, 0.2f, 0.4f))
        }
    }),
    FRIGATE("FRIGATE", "CRUISER", "DESTROYER", build = {
        loft(
            Tone.HULL,
            listOf(
                Rib(-1f, 0.16f, 0.12f),
                Rib(-0.75f, 0.24f, 0.17f),
                Rib(0f, 0.2f, 0.15f),
                Rib(0.6f, 0.13f, 0.1f),
                Rib(1.25f, 0.02f, 0.02f, -0.03f),
            ),
            stripe = 2,
        )
        loft(Tone.HULL, listOf(Rib(-0.7f, 0.1f, 0.1f, 0.18f), Rib(-0.2f, 0.09f, 0.1f, 0.18f), Rib(0.1f, 0.05f, 0.03f, 0.13f)))
        box(Tone.GLASS, Point(0f, 0.24f, -0.2f), Point(0.16f, 0.05f, 0.14f))
        mirrored(Tone.HULL, Point(0.18f, 0f, 0.15f), Point(0.85f, -0.12f, -0.6f), Point(0.85f, -0.12f, -0.9f), Point(0.18f, 0f, -0.8f))
        mirrored(
            Tone.STRIPE,
            Point(0.55f, -0.055f, -0.25f),
            Point(0.85f, -0.115f, -0.6f),
            Point(0.85f, -0.115f, -0.7f),
            Point(0.55f, -0.055f, -0.4f),
        )
        mirrored(Tone.DARK, Point(0.1f, 0.12f, -0.6f), Point(0.3f, 0.5f, -1f), Point(0.3f, 0.5f, -1.12f), Point(0.1f, 0.12f, -0.9f))
        listOf(-0.5f, 0.5f).forEach { side ->
            loft(
                Tone.DARK,
                listOf(Rib(-1.05f, 0.08f, 0.08f, -0.06f), Rib(-0.8f, 0.12f, 0.11f, -0.06f), Rib(-0.35f, 0.05f, 0.05f, -0.06f)),
                side,
            )
            engines += Point(side, -0.06f, -1.07f)
        }
        engines += Point(0f, 0f, -1.02f)
    }),
    ;

    private val shape by lazy { Builder().apply(build) }
    val faces: List<Face> get() = shape.faces
    val engines: List<Point> get() = shape.engines

    companion object {
        fun of(name: String) = entries.firstOrNull { model -> model.names.any { it in name } } ?: FRIGATE
    }
}

private val LIGHT = Point(-0.5f, 0.75f, 0.6f).unit()
private val HULL = Color(0xFFC9CEDC)

private fun Tone.color(tint: Color) =
    when (this) {
        Tone.HULL -> HULL
        Tone.DARK -> Color(0xFF4C5168)
        Tone.STRIPE -> tint
        Tone.GLASS -> Accent.blue
        Tone.PANEL -> Color(0xFF2B57B8)
    }

fun DrawScope.drawSpacecraft(
    model: Spacecraft,
    center: Offset,
    size: Float,
    yaw: Float,
    pitch: Float,
    tint: Color = Accent.yellow,
    hologram: Boolean = false,
    thrust: Float = 0f,
) {
    fun project(point: Point): Offset {
        val closeness = size * CAMERA / (CAMERA - point.z)
        return center + Offset(point.x * closeness, -point.y * closeness)
    }

    fun drawEngines(before: Boolean) {
        if (thrust <= 0f) return
        model.engines.filter { it.turned(yaw, pitch).z > 0f == before }.forEach { engine ->
            val nozzle = project(engine.turned(yaw, pitch))
            val end = project((engine + Point(0f, 0f, -thrust)).turned(yaw, pitch))
            drawTrail(nozzle, end, size * 0.13f)
        }
    }
    drawEngines(before = false)
    model.faces
        .mapNotNull { face ->
            val normal = face.normal.turned(yaw, pitch)
            val points = face.points.map { it.turned(yaw, pitch) }
            val middle = points.reduce(Point::plus) * (1f / points.size)
            val facing = normal.dot(Point(0f, 0f, CAMERA) - middle)
            if (facing <= 0f && !face.isFlat) null else Triple(face, points, if (facing < 0f) normal * -1f else normal)
        }.sortedBy { (_, points, _) -> points.sumOf { it.z.toDouble() } / points.size }
        .forEach { (face, points, normal) ->
            val path =
                Path().apply {
                    points.map(::project).forEachIndexed { index, it -> if (index == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }
                    close()
                }
            if (hologram) {
                drawPath(path, tint.copy(alpha = 0.13f))
                drawPath(path, tint.copy(alpha = 0.75f), style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
            } else {
                val glow = if (face.tone == Tone.GLASS) 0.6f else 0.16f
                val brightness = (glow + 0.95f * normal.dot(LIGHT).coerceAtLeast(0f)).coerceAtMost(1f)
                val color = lerp(Color(0xFF05060C), face.tone.color(tint), brightness)
                drawPath(path, color)
                drawPath(path, lerp(color, Color.White, 0.14f), style = Stroke(1f, join = StrokeJoin.Round))
            }
        }
    drawEngines(before = true)
}

fun noseOf(
    yaw: Float,
    pitch: Float,
): Offset {
    val nose = Point(0f, 0f, NOSE).turned(yaw, pitch)
    return Offset(nose.x, -nose.y) * (CAMERA / (CAMERA - nose.z))
}

fun DrawScope.drawTrail(
    from: Offset,
    to: Offset,
    width: Float,
) {
    val way = to - from
    val length = way.getDistance()
    if (length < 1f) return
    val aside = Offset(-way.y, way.x) / length
    val colors = Constants.colors
    val band = width / colors.size
    colors.forEachIndexed { index, color ->
        val shift = aside * ((index - (colors.size - 1) / 2f) * band)
        drawLine(Brush.linearGradient(listOf(color, Color.Transparent), from, to), from + shift, to + shift, band * 1.15f)
    }
    val core = from + way * 0.25f
    drawLine(Brush.linearGradient(listOf(Color.White, Color.Transparent), from, core), from, core, width * 0.6f, StrokeCap.Round)
}

fun DrawScope.drawHologramBase(
    center: Offset,
    radius: Float,
    color: Color,
) = listOf(1f, 0.7f).forEach {
    val oval = Size(radius * 2 * it, radius * 0.5f * it)
    drawOval(color.copy(alpha = 0.35f * it), center - Offset(oval.width / 2, oval.height / 2), oval, style = Stroke(1.dp.toPx()))
}
