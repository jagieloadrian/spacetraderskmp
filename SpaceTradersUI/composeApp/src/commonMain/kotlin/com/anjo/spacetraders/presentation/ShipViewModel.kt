package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.CargoRequest
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.Survey
import com.anjo.spacetraders.api.SystemWaypoint
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.readableInline
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Clock

data class ShipState(
    val ship: Ship,
    val surveys: List<Survey> = emptyList(),
)

data class Destinations(
    val waypoints: List<SystemWaypoint> = emptyList(),
    val jumpConnections: List<String> = emptyList(),
)

class ShipViewModel(
    private val api: GameApi,
    private val symbol: String,
    private val clock: Clock = Clock.System,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<ShipState>>(Loadable.Loading)
    private val mutableDestinations = MutableStateFlow<Destinations?>(null)
    private var surveys = emptyList<Survey>()

    val state: StateFlow<Loadable<ShipState>> = mutableState.asStateFlow()
    val destinations: StateFlow<Destinations?> = mutableDestinations.asStateFlow()

    fun refresh() = load(mutableState, ::fetch)

    fun orbit() = change("Ship is in orbit") { api.orbit(symbol) }

    fun dock() = change("Ship is docked") { api.dock(symbol) }

    fun openDestinations(ship: Ship) =
        perform {
            val waypoints =
                api
                    .system(ship.nav.systemSymbol)
                    .waypoints
                    .filter { it.symbol != ship.nav.waypointSymbol }
                    .sortedBy { it.squaredDistanceTo(ship) }
            val connections =
                if (ship.nav.route.destination.type == JUMP_GATE && !ship.nav.isInTransit) {
                    api.jumpGate(ship.nav.waypointSymbol).connections
                } else {
                    emptyList()
                }
            mutableDestinations.value = Destinations(waypoints, connections)
            null
        }

    fun closeDestinations() {
        mutableDestinations.value = null
    }

    fun navigate(waypoint: String) = change("Flying to $waypoint") { api.navigate(symbol, waypoint) }

    fun warp(waypoint: String) = change("Warping to $waypoint") { api.warp(symbol, waypoint) }

    fun jump(waypoint: String) = change("Jumped to $waypoint") { api.jump(symbol, waypoint) }

    fun setFlightMode(mode: String) = change("Flight mode is ${readableInline(mode)}") { api.setFlightMode(symbol, mode) }

    fun refuel() =
        perform {
            val cost = api.refuel(symbol).transaction.totalPrice
            refresh()
            "Refuelled for ${credits(cost)}"
        }

    fun jettison(
        good: String,
        units: Int,
    ) = change("Dropped $units units of ${readableInline(good)}") { api.jettison(symbol, CargoRequest(good, units)) }

    fun survey() =
        perform {
            val found = api.survey(symbol).surveys
            surveys = surveys + found
            refresh()
            "Found ${found.size} deposits"
        }

    fun extract(survey: Survey? = null) =
        perform {
            val yield = api.extract(symbol, survey).extraction.yield
            refresh()
            "Extracted ${yield.units} units of ${readableInline(yield.symbol)}"
        }

    fun siphon() =
        perform {
            val yield = api.siphon(symbol).siphon.yield
            refresh()
            "Siphoned ${yield.units} units of ${readableInline(yield.symbol)}"
        }

    fun refine(product: String) = change("Refined ${readableInline(product)}") { api.refine(symbol, product) }

    fun install(part: String) = change("Installed ${readableInline(part)}") { api.install(symbol, part) }

    fun remove(part: String) = change("Removed ${readableInline(part)}") { api.remove(symbol, part) }

    fun negotiateContract() = change("New contract offered. Open the contracts to accept it.") { api.negotiateContract(symbol) }

    private fun change(
        success: String,
        action: suspend () -> Unit,
    ) = perform {
        action()
        refresh()
        success
    }

    private suspend fun fetch(): ShipState {
        val ship = api.ship(symbol)
        surveys = surveys.filter { it.expiration > clock.now() && it.symbol == ship.nav.waypointSymbol }
        return ShipState(ship, surveys)
    }

    companion object {
        const val JUMP_GATE = "JUMP_GATE"
    }
}

private fun SystemWaypoint.squaredDistanceTo(ship: Ship): Int {
    val from = ship.nav.route.destination
    val dx = x - from.x
    val dy = y - from.y
    return dx * dx + dy * dy
}
