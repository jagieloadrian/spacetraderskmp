package com.anjo.spacetraders

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import com.anjo.spacetraders.api.AccountTokenState
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.Extraction
import com.anjo.spacetraders.ui.chooseEffects
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.plugin.module.dsl.module
import kotlin.test.AfterTest

@OptIn(ExperimentalTestApi::class)
abstract class StartedAppTest {
    protected val backend =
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
            .on("GET /api/automation/bots", emptyList<Bot>())
            .on("GET /api/market/places/X1-UA6", Samples.places)
            .on("GET /api/market/supply-chain", mapOf("IRON" to listOf("IRON_ORE")))

    @AfterTest
    fun stopServices() = stopKoin()

    protected fun startedApp(block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(1000, 2400) {
            chooseEffects(false)
            val services = backend.services()
            mainClock.autoAdvance = false
            startKoin {
                module<AppModule>()
                modules(
                    module {
                        single { services.session }
                        single { services.api }
                    },
                )
            }
            setContent { App() }
            mainClock.advanceTimeByFrame()
            runOnUiThread { onRoot().performClick() }
            mainClock.autoAdvance = true
            waitForText("Start")
            click("Start")
            block()
        }

    protected fun ComposeUiTest.openTab(name: String) {
        waitForText(name)
        runOnUiThread { onAllNodesWithText(name)[0].performClick() }
    }

    protected fun ComposeUiTest.openShip() {
        openTab("Fleet")
        click("ORION-1")
        waitForText("Flight mode")
    }

    protected fun ComposeUiTest.openWaypoint() {
        openTab("Map")
        selectPlace("Planet H50")
        click("Open this place")
        waitForText("Traits")
        onNodeWithContentDescription("Back").assertExists()
    }

    protected fun ComposeUiTest.selectPlace(description: String) {
        waitUntilAtLeastOneExists(hasContentDescription(description), 5_000)
        waitForIdle()
        runOnUiThread { onNodeWithContentDescription(description).performClick() }
    }

    protected fun ComposeUiTest.click(text: String) {
        val clickable = hasText(text) and hasClickAction()
        waitUntilAtLeastOneExists(clickable, 5_000)
        val scrollable = onAllNodes(clickable and hasAnyAncestor(hasScrollAction()))
        if (scrollable.fetchSemanticsNodes().isNotEmpty()) scrollable[0].performScrollTo()
        runOnUiThread { onAllNodes(clickable)[0].performClick() }
    }

    protected fun ComposeUiTest.waitForText(text: String) = waitUntilAtLeastOneExists(hasText(text, substring = true), 5_000)

    protected fun sent(route: String) = backend.requests.filter { "${it.method} ${it.path}" == route }.map { it.body }
}
