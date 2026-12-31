package com.anjo.spacetraders.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.pow

private const val MAX_ZOOM = 5f
private const val BODY_GROWTH = 0.7f

data class MapView(
    val zoom: Float = 1f,
    val shift: Offset = Offset.Zero,
) {
    val bodyScale get() = zoom.pow(BODY_GROWTH)

    fun place(
        point: Offset,
        size: Size,
    ) = middle(size) + (point - middle(size) - shift) * zoom

    fun zoomedAt(
        cursor: Offset,
        factor: Float,
        size: Size,
    ): MapView {
        val wanted = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        val fromMiddle = cursor - middle(size)
        return MapView(wanted, shift + fromMiddle / zoom - fromMiddle / wanted).inside(size)
    }

    fun dragged(
        distance: Offset,
        size: Size,
    ) = copy(shift = shift - distance / zoom).inside(size)

    fun towards(
        target: MapView,
        part: Float,
    ) = MapView(zoom + (target.zoom - zoom) * part, shift + (target.shift - shift) * part)

    private fun inside(size: Size): MapView {
        val free = middle(size) * (1f - 1f / zoom)
        return copy(shift = Offset(shift.x.coerceIn(-free.x, free.x), shift.y.coerceIn(-free.y, free.y)))
    }

    companion object {
        fun on(
            point: Offset,
            zoom: Float,
            size: Size,
        ) = MapView(zoom, point - middle(size)).inside(size)

        private fun middle(size: Size) = Offset(size.width / 2, size.height / 2)
    }
}

class MapCamera {
    var view by mutableStateOf(MapView())

    suspend fun flyTo(
        target: MapView,
        millis: Int,
    ) {
        val start = view
        Animatable(0f).animateTo(1f, motion(millis)) { view = start.towards(target, value) }
        view = target
    }
}
