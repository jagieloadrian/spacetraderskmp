package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.Delivery
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipCargoRequest
import com.anjo.spacetraders.ui.Loadable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ContractsState(
    val contracts: List<Contract>,
    val ships: List<Ship>,
)

fun List<Ship>.readyToDeliver(delivery: Delivery): Ship? =
    firstOrNull {
        it.nav.isDocked &&
            it.nav.waypointSymbol == delivery.destinationSymbol &&
            it.cargo.unitsOf(delivery.tradeSymbol) > 0
    }

class ContractsViewModel(
    private val api: GameApi,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<ContractsState>>(Loadable.Loading)

    val state: StateFlow<Loadable<ContractsState>> = mutableState.asStateFlow()

    fun refresh() = load(mutableState, ::fetch)

    fun accept(contract: Contract) =
        perform {
            api.acceptContract(contract.id)
            refresh()
            "Contract accepted"
        }

    fun fulfill(contract: Contract) =
        perform {
            api.fulfillContract(contract.id)
            refresh()
            "Contract fulfilled"
        }

    fun deliver(
        contract: Contract,
        delivery: Delivery,
        ship: Ship,
    ) = perform {
        val units = minOf(delivery.unitsLeft, ship.cargo.unitsOf(delivery.tradeSymbol))
        val updated = api.deliver(contract.id, ShipCargoRequest(ship.symbol, delivery.tradeSymbol, units))
        refresh()
        if (updated.fulfilled) "Contract fulfilled" else "Delivered $units units"
    }

    private suspend fun fetch() = ContractsState(api.contracts().sortedBy { it.fulfilled }, api.ships())
}
