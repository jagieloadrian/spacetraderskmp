package com.anjo.spacetraders.presentation

import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.Delivery
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.TradingPlace
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.MessageState
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenList
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.StatusTag
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import com.anjo.spacetraders.ui.tr
import kotlin.time.Clock
import kotlin.time.Duration

@Composable
fun ContractsContent(
    state: Loadable<ContractsState>,
    onRetry: () -> Unit,
    onAccept: (Contract) -> Unit,
    onFulfill: (Contract) -> Unit,
    onDeliver: (Contract, Delivery, Ship) -> Unit,
    places: List<TradingPlace> = emptyList(),
    clock: Clock = Clock.System,
) {
    LoadableContent(state, onRetry) { (contracts, ships) ->
        if (contracts.isEmpty()) {
            MessageState(
                tr("No contracts"),
                tr("Fly to the headquarters of your faction and ask for a contract on the screen of the ship."),
            )
        } else {
            ScreenList(contracts, { it.id }) { contract ->
                ContractSection(contract, ships, places, clock, { onAccept(contract) }, { onFulfill(contract) }) { delivery, ship ->
                    onDeliver(contract, delivery, ship)
                }
            }
        }
    }
}

@Composable
private fun ContractSection(
    contract: Contract,
    ships: List<Ship>,
    places: List<TradingPlace>,
    clock: Clock,
    onAccept: () -> Unit,
    onFulfill: () -> Unit,
    onDeliver: (Delivery, Ship) -> Unit,
) {
    val remaining = rememberRemaining(contract.nextDeadline, clock)
    val isOpen = !contract.fulfilled && remaining > Duration.ZERO
    val active = contract.accepted && isOpen
    Section(tr("{0} for {1}", readable(contract.type), readable(contract.factionSymbol))) {
        if (isOpen || contract.fulfilled) StatusTag(contract.stateLabel(), contract.stateColor()) else StatusTag(tr("Expired"), Accent.red)
        Fact(tr("Paid on acceptance"), credits(contract.terms.payment.onAccepted))
        Fact(tr("Paid on fulfilment"), credits(contract.terms.payment.onFulfilled))
        if (isOpen && !contract.accepted) Fact(tr("Time to accept"), formatRemaining(remaining))
        if (isOpen) Fact(tr("Time left"), formatRemaining(rememberRemaining(contract.terms.deadline, clock)))
        contract.terms.deliver.forEach { delivery ->
            val ship = ships.readyToDeliver(delivery).takeIf { active && delivery.unitsLeft > 0 }
            Meter(readable(delivery.tradeSymbol), delivery.unitsFulfilled, delivery.unitsRequired, Accent.green)
            ItemRow(tr("Deliver to {0}", delivery.destinationSymbol), "") {
                if (ship != null) {
                    FilledTonalButton(onClick = { onDeliver(delivery, ship) }) { Text(tr("Deliver from {0}", ship.symbol)) }
                }
            }
            if (active && ship == null && delivery.unitsLeft > 0) {
                val sellers = places.filter { delivery.tradeSymbol in it.sells }.joinToString { it.waypointSymbol }
                if (sellers.isNotEmpty()) Note(tr("Sold at {0}", sellers))
            }
        }
        if (active && contract.terms.deliver.none { it.unitsLeft > 0 }) Button(onClick = onFulfill) { Text(tr("Collect payment")) }
        if (isOpen && !contract.accepted) Button(onClick = onAccept) { Text(tr("Accept contract")) }
    }
}

private fun Contract.stateColor() =
    when {
        fulfilled -> Accent.green
        accepted -> Accent.orange
        else -> Accent.blue
    }

private fun Contract.stateLabel() =
    when {
        fulfilled -> tr("Fulfilled")
        accepted -> tr("In progress")
        else -> tr("Offered")
    }
