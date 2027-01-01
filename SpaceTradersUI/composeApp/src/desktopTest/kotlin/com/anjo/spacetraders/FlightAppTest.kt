package com.anjo.spacetraders

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import com.anjo.spacetraders.api.CargoRequest
import com.anjo.spacetraders.api.ExtractRequest
import com.anjo.spacetraders.api.ExtractResult
import com.anjo.spacetraders.api.Extraction
import com.anjo.spacetraders.api.RouteWaypoint
import com.anjo.spacetraders.api.ShipCargo
import com.anjo.spacetraders.api.ShipPart
import com.anjo.spacetraders.api.SurveyResult
import com.anjo.spacetraders.api.TradeResult
import com.anjo.spacetraders.api.Transaction
import com.anjo.spacetraders.presentation.botTasks
import com.anjo.spacetraders.ui.credits
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
class FlightAppTest : StartedAppTest() {
    @Test
    fun `should leave the dock and fly when a place is chosen on the map`() {
        // given
        backend
            .on("GET /api/fleet", pageOf(Samples.dockedShip))
            .on("POST /api/fleet/ORION-1/orbit", "{}")
            .on("POST /api/fleet/ORION-1/navigate", "{}")
        // when
        startedApp {
            openShip()
            click("Choose a destination on the map")
            selectPlace("Asteroid B3")
            click("Send ORION-1 here")

            // then
            waitForText("ORION-1 is flying to X1-UA6-B3")
            sent("POST /api/fleet/ORION-1/orbit") shouldHaveSize 1
            sent("POST /api/fleet/ORION-1/navigate") shouldBe listOf("""{"waypointSymbol":"X1-UA6-B3"}""")
        }
    }

    @Test
    fun `should extract from the survey when it is still valid`() {
        // given
        val asteroid = RouteWaypoint("X1-UA6-H50", "ASTEROID", 40, 0)
        val route =
            Samples.ship.nav.route
                .copy(destination = asteroid)
        val survey = Samples.survey.copy(expiration = Clock.System.now() + 20.minutes)
        backend
            .on("GET /api/fleet/ORION-1", Samples.ship.copy(nav = Samples.ship.nav.copy(route = route)))
            .on("POST /api/fleet/ORION-1/create-survey", SurveyResult(listOf(survey)))
            .on("POST /api/fleet/ORION-1/extract-from-waypoint", ExtractResult(Extraction(CargoRequest("IRON_ORE", 7))))
        // when
        startedApp {
            openShip()
            click("Survey")
            click("Extract here")

            // then
            waitForText("Extracted 7 units of iron ore")
            sent("POST /api/fleet/ORION-1/extract-from-waypoint") shouldBe listOf(Json.encodeToString(ExtractRequest(survey)))
        }
    }

    @Test
    fun `should repair the ship when the price is accepted`() {
        // given
        backend
            .on("GET /api/fleet/ORION-1", Samples.wornShip)
            .on("GET /api/fleet/ORION-1/repair", Transaction(1_250))
            .on("POST /api/fleet/ORION-1/repair", "{}")
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-A1", Samples.waypoint)
        // when
        startedApp {
            openShip()
            click("Repair")
            waitForText("The repair costs ${credits(1_250)}.")
            sent("POST /api/fleet/ORION-1/repair") shouldHaveSize 0
            runOnUiThread { onAllNodesWithText("Repair")[1].performClick() }

            // then
            waitForText("ORION-1 is repaired")
            sent("POST /api/fleet/ORION-1/repair") shouldHaveSize 1
        }
    }

    @Test
    fun `should leave the ship screen when the ship is scrapped`() {
        // given
        backend
            .on("GET /api/fleet/ORION-1", Samples.wornShip)
            .on("GET /api/fleet/ORION-1/scrap", Transaction(9_000))
            .on("POST /api/fleet/ORION-1/scrap", "{}")
            .on("DELETE /api/automation/bots/ORION-1", "")
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-A1", Samples.waypoint)
        // when
        startedApp {
            openShip()
            click("Scrap the ship")
            waitForText("gone for good")
            sent("POST /api/fleet/ORION-1/scrap") shouldHaveSize 0
            runOnUiThread { onAllNodesWithText("Scrap the ship")[1].performClick() }

            // then
            waitForText("Choose a ship to fly it")
            sent("POST /api/fleet/ORION-1/scrap") shouldHaveSize 1
        }
    }

    @Test
    fun `should offer only the possible tasks when a bot is started`() {
        // given
        val siphon = ShipPart("MOUNT_GAS_SIPHON_I", "Gas Siphon I")
        val probe = Samples.ship.copy(cargo = ShipCargo(0, 0, emptyList()), mounts = emptyList())

        // when & then
        botTasks(probe).map { it.symbol } shouldBe listOf("TRADING")
        botTasks(Samples.ship).map { it.symbol } shouldBe listOf("CONTRACTS", "MINING", "TRADING", "JUMP_TRADING")
        botTasks(Samples.ship.copy(mounts = listOf(siphon), cargo = ShipCargo(160, 0, emptyList()))).map { it.symbol } shouldBe
            listOf("CONTRACTS", "SIPHONING", "REFINING", "TRADING", "JUMP_TRADING")
    }

    @Test
    fun `should install a mount from the cargo when the button is pressed`() {
        // given
        backend.on("POST /api/fleet/ORION-1/dock", "{}").on("POST /api/fleet/ORION-1/mount", "{}")
        // when
        startedApp {
            openShip()
            click("Install")

            // then
            waitForText("Installed mount gas siphon I")
            sent("POST /api/fleet/ORION-1/mount") shouldBe listOf("""{"symbol":"MOUNT_GAS_SIPHON_I"}""")
        }
    }

    @Test
    fun `should buy a ship only after a confirmation when the shipyard is open`() {
        // given
        backend.on("POST /api/fleet", "{}")
        // when
        startedApp {
            openWaypoint()
            click("Buy ship")
            waitForText("Buy Mining Drone?")
            sent("POST /api/fleet") shouldHaveSize 0
            runOnUiThread { onAllNodesWithText("Buy ship")[1].performClick() }

            // then
            waitForText("Bought ship mining drone")
            sent("POST /api/fleet") shouldBe listOf("""{"shipType":"SHIP_MINING_DRONE","waypointSymbol":"X1-UA6-H50"}""")
        }
    }

    @Test
    fun `should sell at most the trade volume when a ship is docked at the market`() {
        // given
        backend
            .on("GET /api/fleet", pageOf(Samples.dockedShip))
            .on("GET /api/fleet/ORION-1", Samples.dockedShip)
            .on("POST /api/fleet/ORION-1/sell-cargo", TradeResult(Transaction(2_320)))
        // when
        startedApp {
            openWaypoint()
            waitForText("Iron is made from iron ore.")
            onNode(hasText("Sell 190")).assertIsNotEnabled()
            click("Sell 58")
            waitForText("From 1 to 40, 58 credits each")
            onNode(hasSetTextAction()).performTextReplacement("41")
            runOnUiThread { onNodeWithText("Sell").performClick() }
            waitForText("Enter a number from 1 to 40")
            onNode(hasSetTextAction()).performTextReplacement("40")
            runOnUiThread { onNodeWithText("Sell").performClick() }

            // then
            waitForText("Sold 40 units for")
            sent("POST /api/fleet/ORION-1/sell-cargo") shouldBe listOf("""{"symbol":"IRON_ORE","units":40}""")
        }
    }

    @Test
    fun `should show only shipyards when the filter is chosen`() =
        startedApp {
            // when
            openTab("Map")
            waitUntilAtLeastOneExists(hasContentDescription("Asteroid B1"), 5_000)
            waitUntil { sent("GET /api/solar-system/X1-UA6/waypoints").isNotEmpty() }
            click("Shipyards")

            // then
            waitUntil { onAllNodesWithContentDescription("Asteroid B1").fetchSemanticsNodes().isEmpty() }
            onNodeWithContentDescription("Planet H50").assertExists()
        }

    @Test
    fun `should tell what a place offers when the pointer is over it`() =
        startedApp {
            // when
            openTab("Map")
            waitUntilAtLeastOneExists(hasContentDescription("Gas giant C5"), 5_000)
            onNodeWithContentDescription("Gas giant C5").performMouseInput { moveTo(center) }

            // then
            waitForText("Gas giant C5")
            waitForText("Gas")
        }

    @Test
    fun `should open another system when its star is clicked`() {
        // given
        backend.on("GET /api/solar-system/X1-ZZ9", Samples.system.copy(symbol = "X1-ZZ9"))
        // when
        startedApp {
            openTab("Map")
            click("Show the galaxy")
            selectPlace("X1-ZZ9")

            // then
            waitForText("None of your ships is in this system.")
        }
    }

    @Test
    fun `should return through every opened screen when the player goes back`() =
        startedApp {
            openTab("Fleet")
            click("ORION-1")
            waitForText("Flight mode")
            openTab("Map")
            waitForText("Orange star")

            // when
            selectPlace("Back")
            waitForText("Flight mode")
            selectPlace("Back")
            waitForText("Choose a ship to fly it")
            selectPlace("Back")

            // then
            waitForText("Next server reset")
            onNodeWithContentDescription("Back").assertDoesNotExist()
        }

    @Test
    fun `should highlight the systems that match when the player searches the galaxy`() =
        startedApp {
            // when
            openTab("Map")
            click("Show the galaxy")
            waitUntilAtLeastOneExists(hasContentDescription("X1-ZZ9"), 5_000)
            onNode(hasSetTextAction()).performTextInput("zz")

            // then
            waitForText("Found on the map: 1")
            onNodeWithContentDescription("X1-ZZ9").assertIsSelected()
            onNodeWithContentDescription("X1-UA6").assertIsNotSelected()
            onNodeWithText("Open system X1-ZZ9").assertIsEnabled()
            onNode(hasSetTextAction()).performTextReplacement("nowhere")
            waitForText("No such system on the map")
        }

    @Test
    fun `should update the summary when an action changes the game`() {
        // given
        backend.on("GET /api/automation/bots", Samples.bots).on("POST /api/fleet", "{}")
        // when
        startedApp {
            waitUntilAtLeastOneExists(hasContentDescription("Working bots: 1"), 5_000)
            onNodeWithContentDescription("Your ships: 2").assertExists()
            openWaypoint()
            backend.on("GET /api/fleet", pageOf(Samples.ship, Samples.flyingShip, Samples.distantShip))
            click("Buy ship")
            runOnUiThread { onAllNodesWithText("Buy ship")[1].performClick() }

            // then
            waitUntilAtLeastOneExists(hasContentDescription("Your ships: 3"), 5_000)
        }
    }

    @Test
    fun `should show where each ship is when the player looks for it on the map`() {
        // given
        backend.on("GET /api/fleet", pageOf(Samples.ship, Samples.distantShip))
        // when
        startedApp {
            openTab("Map")
            click("Find my ship")
            waitForText("Planet H50")
            onNodeWithContentDescription("Planet H50").assertIsSelected()
            click("Find my ship")

            // then
            waitForText("Send ORION-1 here")
            onNodeWithContentDescription("Gas giant C5").assertIsSelected()
        }
    }

    @Test
    fun `should lead to the map when no ship is at the opened place`() {
        // given
        backend.on("GET /api/fleet", pageOf(Samples.distantShip))
        // when
        startedApp {
            openWaypoint()
            click("Send a ship here")

            // then
            waitForText("Send ORION-3 here")
        }
    }

    @Test
    fun `should not trade when the bot has moved the ship away`() {
        // given
        backend.on("GET /api/fleet", pageOf(Samples.dockedShip)).on("GET /api/automation/bots", Samples.bots)
        // when
        startedApp {
            openWaypoint()
            waitForText("A bot flies ORION-1")
            backend.on("GET /api/fleet/ORION-1", Samples.dockedShip.copy(nav = Samples.distantShip.nav))
            click("Sell 58")
            runOnUiThread { onNodeWithText("Sell").performClick() }

            // then
            waitForText("ORION-1 has left this place")
            sent("POST /api/fleet/ORION-1/sell-cargo") shouldHaveSize 0
        }
    }

    @Test
    fun `should fill the tank when the market sells fuel`() {
        // given
        val fuel =
            Samples.market.tradeGoods
                .first()
                .copy(symbol = "FUEL")
        backend
            .on("GET /api/fleet", pageOf(Samples.dockedShip))
            .on("GET /api/fleet/ORION-1", Samples.dockedShip)
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/market", Samples.market.copy(tradeGoods = listOf(fuel)))
            .on("POST /api/fleet/ORION-1/refuel-ship", TradeResult(Transaction(72)))
        // when
        startedApp {
            openWaypoint()
            click("Fill the tank of ORION-1")

            // then
            waitForText("Refuelled for 72 credits")
        }
    }
}
