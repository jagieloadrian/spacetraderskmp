package com.anjo.spacetraders

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import com.anjo.spacetraders.api.AccountTokenState
import com.anjo.spacetraders.api.CargoRequest
import com.anjo.spacetraders.api.ExtractRequest
import com.anjo.spacetraders.api.ExtractResult
import com.anjo.spacetraders.api.Extraction
import com.anjo.spacetraders.api.RegistrationSettings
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
class AppTest {
    private val backend =
        FakeBackend()
            .on("GET /api/status", Samples.status)
            .on("GET /api/agents/me", Samples.agent)
            .on("GET /api/account-token", AccountTokenState(configured = true, editable = false))
            .on("GET /api/fleet", pageOf(Samples.ship, Samples.flyingShip))
            .on("GET /api/fleet/ORION-1", Samples.ship)
            .on("GET /api/contracts", pageOf(Samples.contract, Samples.offeredContract))
            .on("GET /api/solar-system", Samples.systems)
            .on("GET /api/solar-system/X1-UA6", Samples.system)
            .on("GET /api/solar-system/X1-UA6/waypoints", pageOf(Samples.waypoint))
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50", Samples.waypoint)
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/market", Samples.market)
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/shipyard", Samples.shipyard)
            .on("GET /api/market/supply-chain", mapOf("IRON" to listOf("IRON_ORE")))

    @Test
    fun `should show the agent and the reset countdown when the local user starts`() =
        startedApp {
            waitForText("Agent ORION")
            waitForText("Next server reset")
        }

    @Test
    fun `should offer a retry when the server is unavailable`() {
        backend.fail("GET /api/agents/me", 502, "The game is not available")
        startedApp {
            waitForText("The game is not available")

            // when
            backend.on("GET /api/agents/me", Samples.agent)
            click("Try again")

            // then
            waitForText("Agent ORION")
        }
    }

    @Test
    fun `should return to the login when the session ends`() {
        backend.fail("GET /api/agents/me", 401, "Sign in is required")
        startedApp { waitForText("Start") }
    }

    @Test
    fun `should register an agent when the player has none`() {
        backend
            .fail("GET /api/agents/me", 404, "You have no agent")
            .on("GET /api/factions", pageOf(*Samples.factions.toTypedArray()))
            .on("POST /api/register", "{}")
        startedApp {
            waitForText("Register an agent")

            // when
            onNode(hasSetTextAction()).performTextInput("ab")
            click("Register agent")
            waitForText("Use from 3 to 14 characters")
            onNode(hasSetTextAction()).performTextReplacement("orion")
            click("Change faction")
            onAllNodesWithText("The Ancients").fetchSemanticsNodes() shouldHaveSize 0
            click("Voidfarers")
            click("Register agent")

            // then
            waitForText("Agent ORION is registered")
            sent("POST /api/register") shouldBe listOf("""{"symbol":"ORION","faction":"VOID"}""")
        }
    }

    @Test
    fun `should ask for the account token before the registration when it is missing`() {
        backend
            .fail("GET /api/agents/me", 404, "You have no agent")
            .on("GET /api/factions", pageOf(*Samples.factions.toTypedArray()))
            .on("GET /api/account-token", AccountTokenState(configured = false, editable = true))
            .on("PUT /api/account-token", "")
        startedApp {
            waitForText("Connect your game account")

            // when
            onNode(hasSetTextAction()).performTextInput("account.token")
            backend.on("GET /api/account-token", AccountTokenState(configured = true, editable = true))
            click("Save token")

            // then
            waitForText("Register an agent")
            sent("PUT /api/account-token") shouldBe listOf("""{"token":"account.token"}""")
            click("Change account token")
            waitForText("Connect your game account")
        }
    }

    @Test
    fun `should deliver only the missing units when a ship is docked at the destination`() {
        backend
            .on("GET /api/fleet", pageOf(Samples.dockedShip))
            .on("POST /api/contracts/contract-1/deliver-cargo", Samples.contract.copy(fulfilled = true))
            .on("POST /api/contracts/contract-2/accept", Samples.contract)
        startedApp {
            openTab("Contracts")
            click("Deliver from ORION-1")
            waitForText("Contract fulfilled")
            click("Accept contract")
            waitUntil { sent("POST /api/contracts/contract-2/accept").isNotEmpty() }

            // then
            sent("POST /api/contracts/contract-1/deliver-cargo") shouldBe
                listOf("""{"shipSymbol":"ORION-1","tradeSymbol":"IRON_ORE","units":48}""")
        }
    }

    @Test
    fun `should collect the payment when everything is delivered but the contract is open`() {
        val delivery = Samples.delivery.copy(unitsFulfilled = Samples.delivery.unitsRequired)
        val delivered = Samples.contract.copy(terms = Samples.contract.terms.copy(deliver = listOf(delivery)))
        backend
            .on("GET /api/contracts", pageOf(delivered))
            .on("POST /api/contracts/contract-1/fulfill", delivered.copy(fulfilled = true))
        startedApp {
            openTab("Contracts")
            click("Collect payment")

            // then
            waitForText("Contract fulfilled")
            sent("POST /api/contracts/contract-1/fulfill").size shouldBe 1
        }
    }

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
            click("Sell")
            waitForText("From 1 to 40")
            onNode(hasSetTextAction()).performTextReplacement("41")
            runOnUiThread { onAllNodesWithText("Sell")[1].performClick() }
            waitForText("Enter a number from 1 to 40")
            onNode(hasSetTextAction()).performTextReplacement("40")
            runOnUiThread { onAllNodesWithText("Sell")[1].performClick() }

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
    fun `should control a bot and the registration when the bots are open`() {
        backend
            .on("GET /api/automation/bots", listOf(Samples.bots.first()))
            .on("GET /api/automation/registration", RegistrationSettings(enabled = false))
            .on("PUT /api/automation/registration", "{}")
            .on("PUT /api/automation/bots/ORION-2", "{}")
            .on("DELETE /api/automation/bots/ORION-1", "")
        startedApp {
            openTab("Bots")
            waitForText("Extracted 5 IRON_ORE")
            click("Start bot")
            click("Trading")
            waitForText("Trading bot started on ORION-2")
            click("Stop bot")
            waitUntil { sent("DELETE /api/automation/bots/ORION-1").isNotEmpty() }
            waitForIdle()
            runOnUiThread { onNode(isToggleable()).performClick() }

            // then
            waitUntil { sent("PUT /api/automation/registration").isNotEmpty() }
            sent("PUT /api/automation/bots/ORION-2") shouldBe listOf("""{"task":"TRADING"}""")
        }
    }

    private fun startedApp(block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(1000, 2400) {
            val services = backend.services()
            mainClock.autoAdvance = false
            setContent { App(services) }
            mainClock.advanceTimeByFrame()
            runOnUiThread { onRoot().performClick() }
            mainClock.autoAdvance = true
            waitForText("Start")
            click("Start")
            block()
        }

    private fun ComposeUiTest.openTab(name: String) {
        waitForText(name)
        runOnUiThread { onAllNodesWithText(name)[0].performClick() }
    }

    private fun ComposeUiTest.openShip() {
        openTab("Fleet")
        click("ORION-1, command")
        waitForText("Extraction")
    }

    private fun ComposeUiTest.openWaypoint() {
        openTab("Systems")
        click("X1-UA6")
        click("X1-UA6-H50")
        waitForText("Market")
        onNodeWithContentDescription("Back").assertExists()
    }

    private fun ComposeUiTest.click(text: String) {
        val clickable = hasText(text) and hasClickAction()
        waitUntilAtLeastOneExists(clickable, 5_000)
        val scrollable = onAllNodes(clickable and hasAnyAncestor(hasScrollAction()))
        if (scrollable.fetchSemanticsNodes().isNotEmpty()) scrollable[0].performScrollTo()
        runOnUiThread { onAllNodes(clickable)[0].performClick() }
    }

    private fun ComposeUiTest.waitForText(text: String) = waitUntilAtLeastOneExists(hasText(text, substring = true), 5_000)

    private fun sent(route: String) = backend.requests.filter { "${it.method} ${it.path}" == route }.map { it.body }
}
