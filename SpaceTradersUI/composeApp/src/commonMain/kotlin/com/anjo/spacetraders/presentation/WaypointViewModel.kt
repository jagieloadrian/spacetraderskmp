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
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WaypointState(
    val waypoint: Waypoint,
    val ships: List<Ship> = emptyList(),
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
        api.ensureDocked(api.ship(ship))
        return action()
    }

    private suspend fun fetch(): WaypointState {
        val waypoint = api.waypoint(symbol)
        val isMarket = waypoint.hasTrait(Trait.MARKETPLACE)
        return WaypointState(
            waypoint = waypoint,
            ships =
                if (isMarket || waypoint.isUnderConstruction) {
                    api.ships().filter { !it.nav.isInTransit && it.nav.waypointSymbol == symbol }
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
