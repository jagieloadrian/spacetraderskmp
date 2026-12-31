package com.anjo.spacetraders.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.loadSetting
import com.anjo.spacetraders.prefersReducedMotion
import com.anjo.spacetraders.saveSetting
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val EFFECTS_SETTING = "effects"
private const val NANOS = 1_000_000_000f
private const val REVEAL_MILLIS = 420
private const val COUNT_MILLIS = 900
private const val STARS = 260
private const val DRIFT = 0.0016f
private const val METEOR_SECONDS = 9f
private const val METEOR_FLIGHT = 0.8f
private const val NEBULA_WIDTH = 384
private const val NEBULA_HEIGHT = 240
private const val NEBULA_MARGIN = 0.06f
private val PARALLAX = 28.dp

var effectsOn by mutableStateOf(true)
    private set

fun restoreEffects() {
    effectsOn = loadSetting(EFFECTS_SETTING)?.toBoolean() ?: !prefersReducedMotion()
}

fun chooseEffects(on: Boolean) {
    effectsOn = on
    saveSetting(EFFECTS_SETTING, on.toString())
}

fun <T> motion(millis: Int): FiniteAnimationSpec<T> = if (effectsOn) tween(millis, easing = FastOutSlowInEasing) else snap()

val LocalTime = staticCompositionLocalOf<FloatState> { mutableFloatStateOf(0f) }

@Composable
private fun rememberTime(): FloatState {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(effectsOn) {
        if (!effectsOn) return@LaunchedEffect
        val before = time.floatValue
        val start = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos { time.floatValue = before + (it - start) / NANOS }
    }
    return time
}

private class BackgroundStar(
    random: Random,
) {
    val x = random.nextFloat()
    val y = random.nextFloat()
    val depth = 0.2f + random.nextFloat() * 0.8f
    val alpha = 0.25f + random.nextFloat() * 0.7f
    val phase = random.nextFloat() * 2 * PI.toFloat()
    val color = STAR_COLORS[random.nextInt(STAR_COLORS.size)]
}

private val STAR_COLORS = listOf(Color.White, Color.White, Color(0xFFBFD9FF), Color(0xFFFFE2BF))

private val nebula by lazy {
    ImageBitmap(NEBULA_WIDTH, NEBULA_HEIGHT).also { image ->
        val size = Size(NEBULA_WIDTH.toFloat(), NEBULA_HEIGHT.toFloat())
        val paint = Paint().apply { shader = NebulaProgram.shader(mapOf("size" to floatArrayOf(size.width, size.height))) }
        Canvas(image).drawRect(0f, 0f, size.width, size.height, paint)
    }
}

@Composable
fun SpaceBackdrop(content: @Composable () -> Unit) {
    val time = rememberTime()
    val stars = remember { Random(1).let { random -> List(STARS) { BackgroundStar(random) } } }
    var pointer by remember { mutableStateOf(Offset.Zero) }
    CompositionLocalProvider(LocalTime provides time, LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val position = awaitPointerEvent(PointerEventPass.Initial).changes.first().position
                            if (effectsOn) pointer = Offset(position.x / size.width - 0.5f, position.y / size.height - 0.5f)
                        }
                    }
                }.drawWithCache {
                    val clouds = nebulaFor(size)
                    onDrawBehind {
                        drawNebula(clouds, time.floatValue, pointer)
                        drawStars(stars, time.floatValue, pointer)
                        drawMeteor(time.floatValue)
                    }
                },
        ) { content() }
    }
}

private fun nebulaFor(size: Size): ImageBitmap {
    val target = IntSize((size.width * (1 + 2 * NEBULA_MARGIN)).roundToInt(), (size.height * (1 + 2 * NEBULA_MARGIN)).roundToInt())
    return ImageBitmap(target.width.coerceAtLeast(1), target.height.coerceAtLeast(1)).also { image ->
        Canvas(image).drawImageRect(nebula, dstSize = target, paint = Paint().apply { filterQuality = FilterQuality.Medium })
    }
}

private fun DrawScope.drawNebula(
    clouds: ImageBitmap,
    time: Float,
    pointer: Offset,
) {
    val margin = Offset(size.width, size.height) * NEBULA_MARGIN
    val drift = Offset(sin(time * 0.03f) / 2 - pointer.x, cos(time * 0.023f) / 2 - pointer.y) * (margin.x.coerceAtMost(margin.y))
    drawImage(
        clouds,
        dstOffset = IntOffset((drift.x - margin.x).roundToInt(), (drift.y - margin.y).roundToInt()),
        dstSize = IntSize(clouds.width, clouds.height),
        filterQuality = FilterQuality.None,
    )
}

private fun DrawScope.drawStars(
    stars: List<BackgroundStar>,
    time: Float,
    pointer: Offset,
) = stars.forEach { star ->
    val across = (star.x + time * DRIFT * star.depth) % 1f
    val shift = pointer * (PARALLAX.toPx() * star.depth)
    val twinkle = 0.75f + 0.25f * sin(time * (0.6f + star.depth) + star.phase)
    drawCircle(star.color, star.depth * 1.3.dp.toPx(), Offset(across * size.width, star.y * size.height) - shift, star.alpha * twinkle)
}

private fun DrawScope.drawMeteor(time: Float) {
    val progress = time % METEOR_SECONDS / METEOR_FLIGHT
    if (time < METEOR_SECONDS || progress > 1f) return
    val random = Random(floor(time / METEOR_SECONDS).toInt())
    val start = Offset(size.width * (0.1f + 0.6f * random.nextFloat()), size.height * 0.5f * random.nextFloat())
    val flight = Offset(0.3f, 0.12f + 0.1f * random.nextFloat()) * size.width
    val head = start + flight * progress
    val tail = start + flight * (progress - 0.3f).coerceAtLeast(0f)
    val light = Color.White.copy(alpha = 1f - progress)
    drawLine(Brush.linearGradient(listOf(Color.Transparent, light), tail, head), tail, head, 2.dp.toPx(), StrokeCap.Round)
}

@Composable
fun Modifier.reveal(): Modifier {
    var revealed by rememberSaveable { mutableStateOf(!effectsOn) }
    val progress = remember { Animatable(if (revealed) 1f else 0f) }
    val light = MaterialTheme.colorScheme.secondary
    LaunchedEffect(Unit) {
        progress.animateTo(1f, motion(REVEAL_MILLIS))
        revealed = true
    }
    return drawWithContent {
        val part = progress.value
        if (part >= 1f) {
            drawContent()
        } else {
            val edge = size.height * part
            clipRect(bottom = edge) { this@drawWithContent.drawContent() }
            drawLine(light, Offset(0f, edge), Offset(size.width, edge), 2.dp.toPx())
        }
    }
}

@Composable
fun rememberCounted(value: Long): Long {
    var shown by remember { mutableLongStateOf(value) }
    LaunchedEffect(value) {
        val from = shown
        Animatable(0f).animateTo(1f, motion(COUNT_MILLIS)) { shown = between(from, value, this.value) }
        shown = value
    }
    return shown
}

fun between(
    from: Long,
    to: Long,
    part: Float,
) = from + ((to - from) * part.toDouble()).toLong()
