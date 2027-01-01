package com.anjo.spacetraders.presentation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.StartedAppTest
import com.anjo.spacetraders.api.Construction
import com.anjo.spacetraders.api.ConstructionMaterial
import com.anjo.spacetraders.api.JumpGate
import com.anjo.spacetraders.api.PricedGood
import com.anjo.spacetraders.api.ShipCargo
import com.anjo.spacetraders.api.ShipTypeEntry
import com.anjo.spacetraders.api.TradeResult
import com.anjo.spacetraders.api.Transaction
import com.anjo.spacetraders.on
import com.anjo.spacetraders.pageOf
import io.kotest.matchers.shouldBe
import kotlin.test.Test

private const val PLACE = "/api/solar-system/X1-UA6/waypoints/X1-UA6-H50"

@OptIn(ExperimentalTestApi::class)
class WaypointScreenTest : StartedAppTest() {
    private val fuel = PricedGood("FUEL", "EXCHANGE", 100, "ABUNDANT", purchasePrice = 72, sellPrice = 68)
    private val freighter = Samples.dockedShip.copy(symbol = "ORION-5", cargo = ShipCargo(80, 0, emptyList()))

    @Test
    fun `should trade with the chosen ship when two ships are at the market`() {
        // given
        backend
            .on("GET /api/fleet", pageOf(Samples.dockedShip, freighter))
            .on("GET /api/fleet/ORION-5", freighter)
            .on("GET $PLACE/market", Samples.market.copy(tradeGoods = Samples.market.tradeGoods + fuel))
            .on("POST /api/fleet/ORION-5/refuel-ship", TradeResult(Transaction(144)))
            .on("POST /api/fleet/ORION-5/purchase-cargo", TradeResult(Transaction(4_200)))

        startedApp {
            openWaypoint()

            // when
            click("Change ship")
            click("Cargo 0 of 80")
            waitForText("Cargo of ORION-5")
            click("Fill the tank of ORION-5")
            waitForText("Refuelled for 144 credits")
            click("Buy 210")
            click("Buy")
            waitForText("Bought 20 units for")

            // then
            sent("POST /api/fleet/ORION-5/purchase-cargo") shouldBe listOf("""{"symbol":"IRON","units":20}""")
        }
    }

    @Test
    fun `should supply the construction when a ship carries the material`() {
        // given
        val materials = listOf(ConstructionMaterial("IRON_ORE", 1_600, 1_570), ConstructionMaterial("FAB_MATS", 400, 400))
        backend
            .on("GET /api/fleet", pageOf(Samples.dockedShip))
            .on("GET /api/fleet/ORION-1", Samples.dockedShip)
            .on("GET $PLACE", Samples.waypoint.copy(type = "JUMP_GATE", isUnderConstruction = true))
            .on("GET $PLACE/construction", Construction(materials, isComplete = false))
            .on("GET $PLACE/jump-gate", JumpGate(listOf("X1-ZZ9-I1")))
            .on("POST $PLACE/construction", "{}")

        startedApp {
            openWaypoint()
            waitForText("X1-ZZ9-I1")

            // when
            click("Supply from ORION-1")

            // then
            waitForText("Supplied 30 units")
            sent("POST $PLACE/construction") shouldBe listOf("""{"shipSymbol":"ORION-1","tradeSymbol":"IRON_ORE","units":30}""")
        }
    }

    @Test
    fun `should explain the missing prices when no ship is at the place`() {
        // given
        val types =
            listOf(
                "PROBE",
                "SIPHON_DRONE",
                "SURVEYOR",
                "ORE_HOUND",
                "LIGHT_SHUTTLE",
                "LIGHT_HAULER",
                "HEAVY_FREIGHTER",
                "REFINING_FREIGHTER",
                "COMMAND_FRIGATE",
                "EXPLORER",
                "INTERCEPTOR",
                "UNKNOWN",
            ).map { ShipTypeEntry("SHIP_$it") }
        backend
            .on("GET /api/fleet", pageOf(Samples.distantShip))
            .on("GET $PLACE/market", Samples.market.copy(tradeGoods = emptyList()))
            .on("GET $PLACE/shipyard", Samples.shipyard.copy(shipTypes = types, ships = emptyList()))

        startedApp {
            // when
            openWaypoint()

            // then
            waitForText("None of your ships is here")
            waitForText("Prices are visible only when one of your ships is here")
            waitForText("Flies to other star systems.")
            onNode(hasText("Imports")).assertExists()
            click("Send a ship here")
            waitForText("Send ORION-3 here")
        }
    }
}
