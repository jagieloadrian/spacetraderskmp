package com.anjo.spacetraders.presentation

import androidx.lifecycle.viewModelScope
import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.CargoRequest
import com.anjo.spacetraders.api.Construction
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.JumpGate
import com.anjo.spacetraders.api.Market
import com.anjo.spacetraders.api.PurchaseShipRequest
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipCargoRequest
import com.anjo.spacetraders.api.Shipyard
import com.anjo.spacetraders.api.Trait
import com.anjo.spacetraders.api.Waypoint
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.readableInline
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

data class WaypointState(
    val waypoint: Waypoint,
    val ships: List<Ship> = emptyList(),
    val automated: Set<String> = emptySet(),
    val market: Market? = null,
    val supplyChain: Map<String, List<String>> = emptyMap(),
    val shipyard: Shipyard? = null,
    val jumpGate: JumpGate? = null,
    val construction: Construction? = null,
)

@KoinViewModel
class WaypointViewModel(
    private val api: GameApi,
    @InjectedParam private val symbol: String,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<WaypointState>>(Loadable.Loading)

    val state: StateFlow<Loadable<WaypointState>> = mutableState.asStateFlow()

    fun refresh() = load(mutableState, fetch = ::fetch)

    fun buyShip(type: String) =
        perform {
            api.buyShip(PurchaseShipRequest(type, symbol))
            refresh()
            tr("Bought {0}", readableInline(type))
        }

    fun buy(
        ship: String,
        cargo: CargoRequest,
    ) = perform {
        val price = docked(ship) { api.buy(ship, cargo) }.transaction.totalPrice
        refresh()
        tr("Bought {0} units for {1}", cargo.units, credits(price))
    }

    fun sell(
        ship: String,
        cargo: CargoRequest,
    ) = perform {
        val price = docked(ship) { api.sell(ship, cargo) }.transaction.totalPrice
        refresh()
        tr("Sold {0} units for {1}", cargo.units, credits(price))
    }

    fun refuel(ship: String) =
        perform {
            val cost = docked(ship) { api.refuel(ship) }.transaction.totalPrice
            refresh()
            tr("Refuelled for {0}", credits(cost))
        }

    fun refreshShips() =
        viewModelScope.launch {
            try {
                val ships = api.ships().filter { it.isHere() }
                val isFirst = (mutableState.value as? Loadable.Ready)?.value?.ships?.isEmpty() == true && ships.isNotEmpty()
                if (isFirst) return@launch load(mutableState, isQuiet = true, ::fetch).join()
                val automated = api.automatedShips()
                mutableState.update {
                    if (it is Loadable.Ready) Loadable.Ready(it.value.copy(ships = ships, automated = automated)) else it
                }
            } catch (_: ApiException) {
                return@launch
            }
        }

    private fun Ship.isHere() = !nav.isInTransit && nav.waypointSymbol == this@WaypointViewModel.symbol

    fun supply(request: ShipCargoRequest) =
        perform {
            docked(request.shipSymbol) { api.supplyConstruction(symbol, request) }
            refresh()
            tr("Supplied {0} units", request.units)
        }

    private suspend fun <T> docked(
        ship: String,
        action: suspend () -> T,
    ): T {
        val current = api.ship(ship)
        if (!current.isHere()) {
            refreshShips()
            throw ApiException(tr("{0} has left this place", ship))
        }
        api.ensureDocked(current)
        return action()
    }

    private suspend fun fetch(): WaypointState {
        val waypoint = api.waypoint(symbol)
        val isMarket = waypoint.hasTrait(Trait.MARKETPLACE)
        return WaypointState(
            waypoint = waypoint,
            ships = api.ships().filter { it.isHere() },
            automated = api.automatedShips(),
            market = if (isMarket) api.market(symbol) else null,
            supplyChain = if (isMarket) api.supplyChain() else emptyMap(),
            shipyard = if (waypoint.hasTrait(Trait.SHIPYARD)) api.shipyard(symbol) else null,
            jumpGate = if (waypoint.type == ShipViewModel.JUMP_GATE) api.jumpGate(symbol) else null,
            construction = if (waypoint.isUnderConstruction) api.construction(symbol) else null,
        )
    }
}
