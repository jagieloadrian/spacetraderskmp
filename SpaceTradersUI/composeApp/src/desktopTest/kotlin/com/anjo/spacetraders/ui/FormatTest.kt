package com.anjo.spacetraders.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.api.StarSystem
import com.anjo.spacetraders.api.SystemWaypoint
import com.anjo.spacetraders.api.systemOf
import com.anjo.spacetraders.presentation.galaxyPositions
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

class FormatTest {
    @Test
    fun `should group digits when a number is long`() {
        // when & then
        formatNumber(0) shouldBe "0"
        formatNumber(999) shouldBe "999"
        formatNumber(1_234_567) shouldBe "1\u00A0234\u00A0567"
        formatNumber(-123_456) shouldBe "-123\u00A0456"
    }

    @Test
    fun `should read like a sentence when a symbol is shown`() {
        // when & then
        readable("IRON_ORE") shouldBe "Iron ore"
        readable("MOUNT_GAS_SIPHON_II") shouldBe "Mount gas siphon II"
        systemOf("X1-UA6-AB1C") shouldBe "X1-UA6"
    }

    @Test
    fun `should space the orbits evenly when the distances differ a lot`() {
        // given
        val near = SystemWaypoint("A", "PLANET", 10, 0)
        val middle = SystemWaypoint("B", "PLANET", 0, 20)
        val far = SystemWaypoint("C", "PLANET", -800, 0)
        val projection = MapProjection(listOf(near, middle, far), Size(200f, 200f))

        // when & then
        projection.orbits
            .zipWithNext { a, b -> ((b - a) * 100).roundToInt() }
            .toSet()
            .size shouldBe 1
        projection.position(far).x shouldBe (0f plusOrMinus 0.01f)
    }

    @Test
    fun `should keep the galaxy inside the map when the coordinates are large`() {
        // given
        val systems = listOf(StarSystem("A", "RED_STAR", -900, 40, emptyList()), StarSystem("B", "RED_STAR", 700, 90, emptyList()))

        // when & then
        galaxyPositions(systems, Size(300f, 200f), 20f) shouldBe mapOf("A" to Offset(20f, 180f), "B" to Offset(280f, 20f))
    }

    @Test
    fun `should draw a moon beside its planet when both have the same position`() {
        // given
        val planet = SystemWaypoint("A", "PLANET", 100, 0)
        val moon = SystemWaypoint("B", "MOON", 100, 0, orbits = "A")
        val projection = MapProjection(listOf(planet, moon), Size(200f, 200f))

        // when & then
        (projection.position(moon) - projection.position(planet)).getDistance() shouldBeGreaterThan 10f
    }

    @Test
    fun `should show the flown part of the route when the departure is known`() {
        // given
        val route = Samples.flyingShip.nav.route

        // when & then
        route.copy(departureTime = Samples.now - 21.minutes).progress(Samples.now) shouldBe 0.75f
        route.copy(departureTime = null).progress(Samples.now) shouldBe null
        route.copy(departureTime = route.arrival).progress(Samples.now) shouldBe null
    }

    @Test
    fun `should move or leave out a label when its place is taken`() {
        // given
        val label = Size(20f, 10f)
        val anchor = Offset(100f, 100f)
        val below = labelPlace(anchor, label, 5f, emptyList())
        val beside = labelPlace(anchor, label, 5f, listOfNotNull(below))

        // when & then
        below shouldBe Rect(Offset(90f, 105f), label)
        beside shouldBe Rect(Offset(90f, 85f), label)
        labelPlace(anchor, label, 5f, listOf(Rect(0f, 0f, 200f, 200f))) shouldBe null
    }

    @Test
    fun `should put the description below the place when the sides are too narrow`() {
        // given
        val phone = Size(360f, 640f)
        val box = Size(260f, 120f)

        // when & then
        calloutCorner(Offset(180f, 200f), box, phone, 20f) shouldBe Offset(50f, 220f)
        calloutCorner(Offset(180f, 600f), box, phone, 20f) shouldBe Offset(50f, 460f)
        calloutCorner(Offset(40f, 200f), box, phone, 20f) shouldBe Offset(60f, 140f)
    }
}
