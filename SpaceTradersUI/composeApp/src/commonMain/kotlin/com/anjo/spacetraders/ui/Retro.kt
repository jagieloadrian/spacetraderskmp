package com.anjo.spacetraders.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.utils.Constants

private val STRIPE = 2.dp
private val SHADOW_STEP = 2.dp
private val OUTLINE = 5.dp
private val CORNER = 14.dp
private const val PANEL_ALPHA = 0.84f
private const val GLINT_WIDTH = 0.18f
private const val GLINT_SECONDS = 7f

val PanelShape = CutCornerShape(topEnd = CORNER, bottomStart = CORNER)

@Composable
fun Modifier.panel(color: Color): Modifier {
    val line = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.secondary
    return clip(PanelShape)
        .background(color.copy(alpha = PANEL_ALPHA))
        .border(1.dp, line, PanelShape)
        .drawBehind {
            val arm = CORNER.toPx() * 1.6f
            val width = 3.dp.toPx()
            drawLine(accent, Offset.Zero, Offset(arm, 0f), width)
            drawLine(accent, Offset.Zero, Offset(0f, arm), width)
            drawLine(accent, Offset(size.width, size.height), Offset(size.width - arm, size.height), width)
            drawLine(accent, Offset(size.width, size.height), Offset(size.width, size.height - arm), width)
        }
}

@Composable
fun RainbowStripe() {
    val time = LocalTime.current
    Column(
        Modifier.drawWithContent {
            drawContent()
            val reach = size.width * GLINT_WIDTH
            val left = (time.floatValue / GLINT_SECONDS % 1f) * (size.width + reach) - reach
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent), left, left + reach),
            )
        },
    ) {
        Constants.colors.forEach { Box(Modifier.fillMaxWidth().height(STRIPE).background(it)) }
    }
}

@Composable
fun RainbowText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val colors = Constants.colors
    Box(Modifier.padding(end = SHADOW_STEP * colors.size, bottom = SHADOW_STEP * colors.size)) {
        colors.reversed().forEachIndexed { index, color ->
            val distance = SHADOW_STEP * (colors.size - index)
            Text(text, Modifier.offset(distance, distance).clearAndSetSemantics {}, color = color, style = style)
        }
        val outline = with(LocalDensity.current) { Stroke(OUTLINE.toPx()) }
        Text(text, Modifier.clearAndSetSemantics {}, color = Color.Black, style = style.copy(drawStyle = outline))
        Text(text, modifier, style = style)
    }
}
