package com.anjo.spacetraders.presentation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.StartedAppTest
import com.anjo.spacetraders.api.CargoRequest
import com.anjo.spacetraders.api.Cooldown
import com.anjo.spacetraders.api.Extraction
import com.anjo.spacetraders.api.JumpGate
import com.anjo.spacetraders.api.RouteWaypoint
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipPart
import com.anjo.spacetraders.api.SiphonResult
import com.anjo.spacetraders.api.TradeResult
import com.anjo.spacetraders.api.Transaction
import com.anjo.spacetraders.on
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
class ShipScreenTest : StartedAppTest() {
    private val siphon = ShipPart("MOUNT_GAS_SIPHON_I", "Gas Siphon I")
    private val warpDrive = ShipPart("MODULE_WARP_DRIVE_I", "Warp Drive I")

    init {
        backend
            .on("POST /api/fleet/ORION-1/orbit", "{}")
            .on("POST /api/fleet/ORION-1/dock", "{}")
    }

    @Test
    fun `should send the flight orders when the player commands the ship`() {
        // given
        backend
            .on("GET /api/fleet/ORION-1", at("JUMP_GATE").copy(modules = listOf(warpDrive)))
            .on("PATCH /api/fleet/ORION-1/flight-mode", "{}")
            .on("POST /api/fleet/ORION-1/refuel-ship", TradeResult(Transaction(720)))
            .on("POST /api/fleet/ORION-1/negotiate-contract", "{}")
            .on("POST /api/fleet/ORION-1/warp", "{}")
            .on("POST /api/fleet/ORION-1/jump", "{}")
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/jump-gate", JumpGate(listOf("X1-ZZ9-I1")))

        startedApp {
            openShip()

            // when
            order("Burn", "Flight mode is burn")
            order("Refuel", "Refuelled for 720 credits")
            order("Ask for a contract", "New contract offered")
            click("Warp to another system")
            onNode(hasSetTextAction()).performTextInput("x1-zz9-a1")
            order("Start warp", "Warping to X1-ZZ9-A1")
            click("Jump to another system")
            order("X1-ZZ9-I1", "Jumped to X1-ZZ9-I1")

            // then
            sent("PATCH /api/fleet/ORION-1/flight-mode") shouldBe listOf("""{"flightMode":"BURN"}""")
            sent("POST /api/fleet/ORION-1/warp") shouldBe listOf("""{"waypointSymbol":"X1-ZZ9-A1"}""")
            sent("POST /api/fleet/ORION-1/jump") shouldBe listOf("""{"waypointSymbol":"X1-ZZ9-I1"}""")
        }
    }

    @Test
    fun `should work with the cargo and the equipment when the ship stands still`() {
        // given
        backend
            .on("GET /api/fleet/ORION-1", at("GAS_GIANT").copy(mounts = listOf(siphon)))
            .on("POST /api/fleet/ORION-1/extract-gas", SiphonResult(Extraction(CargoRequest("HYDROCARBON", 9))))
            .on("POST /api/fleet/ORION-1/refine-on-ship", "{}")
            .on("POST /api/fleet/ORION-1/jettison-resources", "{}")
            .on("DELETE /api/fleet/ORION-1/mount", "{}")

        startedApp {
            openShip()

            // when
            order("Siphon gas", "Siphoned 9 units of hydrocarbon")
            click("Refine")
            onNode(hasSetTextAction()).performTextInput("copp")
            order("Copper", "Refined copper")
            click("Drop")
            onNode(hasSetTextAction()).performTextReplacement("3")
            order("Drop cargo", "Dropped 3 units of iron ore")
            click("Show equipment: 3")
            order("Remove", "Removed mount gas siphon I")
            click("Hide equipment")

            // then
            sent("POST /api/fleet/ORION-1/refine-on-ship") shouldBe listOf("""{"produce":"COPPER"}""")
            sent("POST /api/fleet/ORION-1/jettison-resources") shouldBe listOf("""{"symbol":"IRON_ORE","units":3}""")
            sent("DELETE /api/fleet/ORION-1/mount") shouldBe listOf("""{"symbol":"MOUNT_GAS_SIPHON_I"}""")
        }
    }

    @Test
    fun `should hide the work buttons when the ship cools down`() {
        // given
        val cooling = Cooldown(Clock.System.now() + 20.minutes)
        backend.on("GET /api/fleet/ORION-1", at("ASTEROID").copy(cooldown = cooling))

        startedApp {
            // when
            openShip()

            // then
            waitForText("Ready in 00:")
            onNode(hasText("Extract")).assertDoesNotExist()
        }
    }

    @Test
    fun `should give the ship to a bot and take it back when the player asks`() {
        // given
        backend
            .on("PUT /api/automation/bots/ORION-1", "{}")
            .on("DELETE /api/automation/bots/ORION-1", "")

        startedApp {
            openShip()

            // when
            click("Start bot")
            backend.on("GET /api/automation/bots", Samples.bots)
            order("Mining", "Mining bot started on ORION-1")
            waitForText("The bot decides where this ship flies")
            order("Stop bot", "Bot stopped on ORION-1")

            // then
            sent("PUT /api/automation/bots/ORION-1") shouldBe listOf("""{"task":"MINING"}""")
            sent("DELETE /api/automation/bots/ORION-1").size shouldBe 1
        }
    }

    private fun at(type: String): Ship {
        val nav = Samples.ship.nav
        return Samples.ship.copy(nav = nav.copy(route = nav.route.copy(destination = RouteWaypoint("X1-UA6-H50", type, 40, 0))))
    }

    private fun ComposeUiTest.order(
        button: String,
        answer: String,
    ) {
        click(button)
        waitForText(answer)
        waitForIdle()
    }
}
