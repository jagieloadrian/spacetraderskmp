package com.anjo.spacetraders.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.api.SystemWaypoint
import com.anjo.spacetraders.api.systemOf
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

class FormatTest {
    @Test
    fun `should group digits when a number is long`() {
        formatNumber(0) shouldBe "0"
        formatNumber(999) shouldBe "999"
        formatNumber(1_234_567) shouldBe "1\u00A0234\u00A0567"
        formatNumber(-123_456) shouldBe "-123\u00A0456"
    }

    @Test
    fun `should read like a sentence when a symbol is shown`() {
        readable("IRON_ORE") shouldBe "Iron ore"
        readable("MOUNT_GAS_SIPHON_II") shouldBe "Mount gas siphon II"
        systemOf("X1-UA6-AB1C") shouldBe "X1-UA6"
    }

    @Test
    fun `should find the closest waypoint when the map is tapped`() {
        // given
        val near = SystemWaypoint("A", "PLANET", 100, 0)
        val far = SystemWaypoint("B", "PLANET", 0, 400)
        val projection = MapProjection(listOf(near, far), Size(200f, 200f))

        // then
        projection.position(near) shouldBe Offset(146f, 100f)
        projection.position(far) shouldBe Offset(100f, 8f)
        projection.nearest(listOf(near, far), Offset(141f, 104f), within = 24f) shouldBe near
        projection.nearest(listOf(near, far), Offset(50f, 150f), within = 24f) shouldBe null
    }

    @Test
    fun `should draw a moon beside its planet when both have the same position`() {
        // given
        val planet = SystemWaypoint("A", "PLANET", 100, 0)
        val moon = SystemWaypoint("B", "MOON", 100, 0, orbits = "A")
        val projection = MapProjection(listOf(planet, moon), Size(200f, 200f))

        // then
        (projection.position(moon) - projection.position(planet)).getDistance() shouldBeGreaterThan 10f
    }

    @Test
    fun `should show the flown part of the route when the departure is known`() {
        // given
        val route = Samples.flyingShip.nav.route

        // then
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

        // then
        below shouldBe Rect(Offset(90f, 105f), label)
        beside shouldBe Rect(Offset(90f, 85f), label)
        labelPlace(anchor, label, 5f, listOf(Rect(0f, 0f, 200f, 200f))) shouldBe null
    }
}
