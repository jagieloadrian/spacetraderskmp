package com.anjo.spacetraders.presentation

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WaypointState(
    val waypoint: Waypoint,
    val dockedShips: List<Ship> = emptyList(),
    val market: Market? = null,
    val supplyChain: Map<String, List<String>> = emptyMap(),
    val shipyard: Shipyard? = null,
    val jumpGate: JumpGate? = null,
    val construction: Construction? = null,
)

class WaypointViewModel(
    private val api: GameApi,
    private val symbol: String,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<WaypointState>>(Loadable.Loading)

    val state: StateFlow<Loadable<WaypointState>> = mutableState.asStateFlow()

    fun refresh() = load(mutableState, ::fetch)

    fun buyShip(type: String) =
        perform {
            api.buyShip(PurchaseShipRequest(type, symbol))
            refresh()
            "Bought ${readableInline(type)}"
        }

    fun buy(
        ship: String,
        cargo: CargoRequest,
    ) = perform {
        val price = api.buy(ship, cargo).transaction.totalPrice
        refresh()
        "Bought ${cargo.units} units for ${credits(price)}"
    }

    fun sell(
        ship: String,
        cargo: CargoRequest,
    ) = perform {
        val price = api.sell(ship, cargo).transaction.totalPrice
        refresh()
        "Sold ${cargo.units} units for ${credits(price)}"
    }

    fun supply(request: ShipCargoRequest) =
        perform {
            api.supplyConstruction(symbol, request)
            refresh()
            "Supplied ${request.units} units"
        }

    private suspend fun fetch(): WaypointState {
        val waypoint = api.waypoint(symbol)
        val isMarket = waypoint.hasTrait(Trait.MARKETPLACE)
        return WaypointState(
            waypoint = waypoint,
            dockedShips =
                if (isMarket || waypoint.isUnderConstruction) {
                    api.ships().filter { it.nav.isDocked && it.nav.waypointSymbol == symbol }
                } else {
                    emptyList()
                },
            market = if (isMarket) api.market(symbol) else null,
            supplyChain = if (isMarket) api.supplyChain() else emptyMap(),
            shipyard = if (waypoint.hasTrait(Trait.SHIPYARD)) api.shipyard(symbol) else null,
            jumpGate = if (waypoint.type == ShipViewModel.JUMP_GATE) api.jumpGate(symbol) else null,
            construction = if (waypoint.isUnderConstruction) api.construction(symbol) else null,
        )
    }
}
