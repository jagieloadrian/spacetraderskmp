package com.anjo.spacetraders

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.anjo.spacetraders.api.CargoRequest
import com.anjo.spacetraders.api.ExtractRequest
import com.anjo.spacetraders.api.ExtractResult
import com.anjo.spacetraders.api.Extraction
import com.anjo.spacetraders.api.SurveyResult
import com.anjo.spacetraders.api.TradeResult
import com.anjo.spacetraders.api.Transaction
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
class FlightAppTest : StartedAppTest() {
    @Test
    fun `should navigate when a destination is chosen`() {
        backend.on("POST /api/fleet/ORION-1/navigate", "{}")
        startedApp {
            openShip()
            click("Choose a destination")
            click("X1-UA6-B3")

            // then
            waitForText("Flying to X1-UA6-B3")
            sent("POST /api/fleet/ORION-1/navigate") shouldBe listOf("""{"waypointSymbol":"X1-UA6-B3"}""")
        }
    }

    @Test
    fun `should extract from the survey when it is still valid`() {
        val survey = Samples.survey.copy(expiration = Clock.System.now() + 20.minutes)
        backend
            .on("POST /api/fleet/ORION-1/create-survey", SurveyResult(listOf(survey)))
            .on("POST /api/fleet/ORION-1/extract-from-waypoint", ExtractResult(Extraction(CargoRequest("IRON_ORE", 7))))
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
    fun `should install a mount from the cargo when the button is pressed`() {
        backend.on("POST /api/fleet/ORION-1/mount", "{}")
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
        backend.on("POST /api/fleet", "{}")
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
        backend
            .on("GET /api/fleet", pageOf(Samples.dockedShip))
            .on("POST /api/fleet/ORION-1/sell-cargo", TradeResult(Transaction(2_320)))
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
    fun `should list only shipyards when the filter is chosen`() =
        startedApp {
            openTab("Systems")
            click("X1-UA6")
            waitForText("X1-UA6-B1")
            click("Shipyards")

            // then
            waitUntil { onAllNodesWithText("X1-UA6-B1").fetchSemanticsNodes().isEmpty() }
            waitForText("X1-UA6-H50")
            backend.requests.last().query shouldBe "page=1&traits=SHIPYARD"
        }

    @Test
    fun `should show own ships when a system is open`() =
        startedApp {
            openTab("Systems")
            click("X1-UA6")

            // then
            waitForText("ORION-1 is here")
            waitForText("ORION-2 is on the way")
        }
}
