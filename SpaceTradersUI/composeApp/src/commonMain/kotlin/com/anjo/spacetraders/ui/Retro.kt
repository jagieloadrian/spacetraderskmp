package com.anjo.spacetraders.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

@Composable
fun RainbowStripe() {
    Column {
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
