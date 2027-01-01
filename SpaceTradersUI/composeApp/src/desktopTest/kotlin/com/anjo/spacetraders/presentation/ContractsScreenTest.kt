package com.anjo.spacetraders.presentation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.SpaceTradersTheme
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalTestApi::class)
class ContractsScreenTest {
    @Test
    fun `should not offer a contract when the time to accept it has passed`() =
        check(
            Samples.offeredContract.copy(deadlineToAccept = Samples.now - 1.hours),
            "Accept contract",
        )

    @Test
    fun `should not offer a delivery when the deadline has passed`() =
        check(
            Samples.contract.copy(terms = Samples.contract.terms.copy(deadline = Samples.now - 1.hours)),
            "Deliver from ORION-1",
        )

    private fun check(
        contract: Contract,
        action: String,
    ) = runDesktopComposeUiTest {
        // when
        setContent {
            SpaceTradersTheme {
                val state = Loadable.Ready(ContractsState(listOf(contract), listOf(Samples.ship)))
                ContractsContent(state, {}, {}, {}, { _, _, _ -> }, clock = Samples.clock)
            }
        }

        // then
        onNodeWithText("Expired").assertExists()
        onNodeWithText(action).assertDoesNotExist()
    }
}
