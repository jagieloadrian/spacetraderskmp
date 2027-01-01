package com.anjo.spacetraders

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.anjo.spacetraders.api.AccountTokenState
import com.anjo.spacetraders.api.Extraction
import com.anjo.spacetraders.api.RegistrationSettings
import com.anjo.spacetraders.ui.Language
import com.anjo.spacetraders.ui.chooseEffects
import com.anjo.spacetraders.ui.chooseLanguage
import com.anjo.spacetraders.ui.effectsOn
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
class AppTest : StartedAppTest() {
    @Test
    fun `should show the agent and the reset countdown when the local user starts`() =
        startedApp {
            // when & then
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
    fun `should show the other ship when it is opened from the side panel`() {
        // given
        backend.on("GET /api/fleet/ORION-2", Samples.flyingShip)

        startedApp(width = 1200) {
            openShip()

            // when
            click("ORION-2")

            // then
            waitUntil(timeoutMillis = 5_000) { sent("GET /api/fleet/ORION-2").isNotEmpty() }
        }
    }

    @Test
    fun `should return to the login when the session ends`() {
        // given
        backend.fail("GET /api/agents/me", 401, "Sign in is required")

        // when & then
        startedApp {
            waitUntil(timeoutMillis = 5_000) { sent("GET /api/agents/me").isNotEmpty() }
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Fleet").fetchSemanticsNodes().isEmpty() }
            waitForText("Start")
        }
    }

    @Test
    fun `should register an agent when the player has none`() {
        backend
            .fail("GET /api/agents/me", 404, "You have no agent")
            .on("GET /api/factions", pageOf(*Samples.factions.toTypedArray()))
            .on("POST /api/register", "{}")
        startedApp {
            waitForText("Start a new game")

            // when
            onNode(hasSetTextAction()).performTextInput("ab")
            click("Start as Cosmic Engineers")
            waitForText("Use from 3 to 14 characters")
            onNode(hasSetTextAction()).performTextReplacement("orion")
            onAllNodesWithText("The Ancients").fetchSemanticsNodes() shouldHaveSize 0
            click("Voidfarers")
            click("Start as Voidfarers")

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
            waitForText("Start a new game")
            sent("PUT /api/account-token") shouldBe listOf("""{"token":"account.token"}""")
            click("Change account token")
            waitForText("Connect your game account")
        }
    }

    @Test
    fun `should deliver only the missing units when a ship is docked at the destination`() {
        // given
        backend
            .on("GET /api/fleet", pageOf(Samples.dockedShip))
            .on("POST /api/contracts/contract-1/deliver-cargo", Samples.contract.copy(fulfilled = true))
            .on("POST /api/contracts/contract-2/accept", Samples.contract)
        // when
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
        // given
        val delivery = Samples.delivery.copy(unitsFulfilled = Samples.delivery.unitsRequired)
        val delivered = Samples.contract.copy(terms = Samples.contract.terms.copy(deliver = listOf(delivery)))
        backend
            .on("GET /api/contracts", pageOf(delivered))
            .on("POST /api/contracts/contract-1/fulfill", delivered.copy(fulfilled = true))
        // when
        startedApp {
            openTab("Contracts")
            click("Collect payment")

            // then
            waitForText("Contract fulfilled")
            sent("POST /api/contracts/contract-1/fulfill").size shouldBe 1
        }
    }

    @Test
    fun `should start and stop a bot when the player asks for it on the fleet`() {
        // given
        backend
            .on("GET /api/automation/bots", Samples.bots)
            .on("PUT /api/automation/bots/ORION-2", "{}")
            .on("DELETE /api/automation/bots/ORION-1", "")
            .on("DELETE /api/automation/bots/ORION-9", "")
        // when
        startedApp {
            openTab("Fleet")
            waitForText("Extracted 5 IRON_ORE")
            click("Start bot")
            click("Trading")
            waitForText("Trading bot started on ORION-2")
            click("Stop bot")
            waitUntil { sent("DELETE /api/automation/bots/ORION-1").isNotEmpty() }
            waitForIdle()
            click("Remove bot")

            // then
            waitUntil { sent("DELETE /api/automation/bots/ORION-9").isNotEmpty() }
            sent("PUT /api/automation/bots/ORION-2") shouldBe listOf("""{"task":"TRADING"}""")
        }
    }

    @Test
    fun `should switch the registration after a reset when the player toggles it`() {
        // given
        backend
            .on("GET /api/automation/registration", RegistrationSettings(enabled = false))
            .on("PUT /api/automation/registration", "{}")
        // when
        startedApp {
            waitForText("Register the agent again")
            runOnUiThread { onNode(isToggleable()).performClick() }

            // then
            waitUntil { sent("PUT /api/automation/registration").isNotEmpty() }
        }
    }

    @Test
    fun `should show the fleet and open a ship when the agent plays`() {
        // given
        backend.on("GET /api/automation/bots", listOf(Samples.bots.first()))
        // when
        startedApp {
            waitForText("Mining bot. Extracted 5 IRON_ORE")
            click("ORION-1")

            // then
            waitForText("Flight mode")
        }
    }

    @Test
    fun `should remember the choice when the player turns the animations on`() =
        startedApp {
            // when
            openTab("English")
            click("Animations")

            // then
            waitUntil { effectsOn }
            loadSetting("effects") shouldBe "true"
            chooseEffects(false)
        }

    @Test
    fun `should speak Polish when the player chooses it`() =
        try {
            startedApp {
                // when
                click("English")
                click("Polski")

                // then
                waitForText("Siedziba")
                waitForText("175 000 kredytów")
                loadSetting("language") shouldBe "pl"
            }
        } finally {
            chooseLanguage(Language.ENGLISH)
        }
}
