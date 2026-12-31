package com.anjo.spacetradersservice.controllerunit

import com.anjo.spacetradersservice.automation.GameSamples
import com.anjo.spacetradersservice.automation.IRON_MARKET
import com.anjo.spacetradersservice.automation.ORE_MARKET
import com.anjo.spacetradersservice.automation.SystemAtlas
import com.anjo.spacetradersservice.controller.MarketController
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class MarketControllerTest {
    private val atlas = mockk<SystemAtlas>()
    private val controller = MarketController(mockk(), atlas)

    @Test
    fun `should tell what every market sells and buys when the system is known`() =
        runTest {
            // given
            coEvery { atlas.map("X1-T") } returns GameSamples.map

            // when
            val places = controller.getTradingPlaces("X1-T").associateBy { it.waypointSymbol }

            // then
            places.getValue(IRON_MARKET).sells shouldBe setOf("IRON")
            places.getValue(IRON_MARKET).x shouldBe 100
            places.getValue(ORE_MARKET).buys shouldBe setOf("IRON_ORE")
            places.getValue(ORE_MARKET).sells shouldBe emptySet()
        }
}
