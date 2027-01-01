package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.CargoRequest
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.Survey
import com.anjo.spacetraders.api.SystemWaypoint
import com.anjo.spacetraders.api.Trait
import com.anjo.spacetraders.api.Transaction
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.readableInline
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Clock

data class ShipState(
    val ship: Ship,
    val surveys: List<Survey> = emptyList(),
    val bot: Bot? = null,
    val atShipyard: Boolean = false,
)

data class ServiceOffer(
    val isScrap: Boolean,
    val price: Long,
)

@KoinViewModel
class ShipViewModel(
    private val api: GameApi,
    @InjectedParam private val symbol: String,
    private val clock: Clock = Clock.System,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<ShipState>>(Loadable.Loading)
    private val mutableJumps = MutableStateFlow<List<String>>(emptyList())
    private var surveys = emptyList<Survey>()

    val state: StateFlow<Loadable<ShipState>> = mutableState.asStateFlow()
    private val mutableOffer = MutableStateFlow<ServiceOffer?>(null)
    private val mutableScrapped = MutableStateFlow(false)

    val offer: StateFlow<ServiceOffer?> = mutableOffer.asStateFlow()
    val scrapped: StateFlow<Boolean> = mutableScrapped.asStateFlow()
    val jumps: StateFlow<List<String>> = mutableJumps.asStateFlow()

    fun refresh() = load(mutableState, fetch = ::fetch)

    fun poll() = load(mutableState, isQuiet = true, ::fetch)

    fun openJumps() =
        perform {
            val ship = api.ship(symbol)
            val connections = api.jumpGate(ship.nav.waypointSymbol).connections
            mutableJumps.value = connections
            if (connections.isEmpty()) tr("This gate is not connected to another system") else null
        }

    fun closeJumps() {
        mutableJumps.value = emptyList()
    }

    fun askForRepair() = ask(isScrap = false) { api.repairPrice(symbol) }

    fun askForScrap() = ask(isScrap = true) { api.scrapPrice(symbol) }

    fun closeOffer() {
        mutableOffer.value = null
    }

    fun repair() = change(tr("{0} is repaired", symbol)) { docked { api.repair(symbol) } }

    fun scrap() =
        act {
            val hadBot = api.bots().any { it.shipSymbol == symbol && it.active }
            api.stopBot(symbol)
            try {
                docked { api.scrap(symbol) }
            } catch (e: ApiException) {
                throw if (hadBot) ApiException(tr("{0} The bot of {1} is stopped.", e.message.orEmpty(), symbol), e.status) else e
            }
            mutableScrapped.value = true
            null
        }

    private fun act(action: suspend () -> String?) =
        perform {
            try {
                action()
            } finally {
                if (!mutableScrapped.value) refresh()
            }
        }

    private fun ask(
        isScrap: Boolean,
        price: suspend () -> Transaction,
    ) = act {
        mutableOffer.value = ServiceOffer(isScrap, docked { price() }.totalPrice)
        null
    }

    fun warp(waypoint: String) = change(tr("Warping to {0}", waypoint)) { inOrbit { api.warp(symbol, waypoint) } }

    fun jump(waypoint: String) =
        change(tr("Jumped to {0}", waypoint)) {
            inOrbit { api.jump(symbol, waypoint) }
            closeJumps()
        }

    fun setFlightMode(mode: String) = change(tr("Flight mode is {0}", readableInline(mode))) { api.setFlightMode(symbol, mode) }

    fun refuel() =
        act {
            val cost = docked { api.refuel(symbol) }.transaction.totalPrice
            tr("Refuelled for {0}", credits(cost))
        }

    fun jettison(
        good: String,
        units: Int,
    ) = change(tr("Dropped {0} units of {1}", units, readableInline(good))) { api.jettison(symbol, CargoRequest(good, units)) }

    fun survey() =
        act {
            val found = inOrbit { api.survey(symbol) }.surveys
            surveys = surveys + found
            tr("Found {0} deposits", found.size)
        }

    fun extract(survey: Survey? = null) =
        act {
            val yield = inOrbit { api.extract(symbol, survey) }.extraction.yield
            tr("Extracted {0} units of {1}", yield.units, readableInline(yield.symbol))
        }

    fun siphon() =
        act {
            val yield = inOrbit { api.siphon(symbol) }.siphon.yield
            tr("Siphoned {0} units of {1}", yield.units, readableInline(yield.symbol))
        }

    fun refine(product: String) = change(tr("Refined {0}", readableInline(product))) { inOrbit { api.refine(symbol, product) } }

    fun install(part: String) = change(tr("Installed {0}", readableInline(part))) { docked { api.install(symbol, part) } }

    fun remove(part: String) = change(tr("Removed {0}", readableInline(part))) { docked { api.remove(symbol, part) } }

    fun startBot(task: String) = change(tr("{0} bot started on {1}", readable(task), symbol)) { api.startBot(symbol, task) }

    fun stopBot() = change(tr("Bot stopped on {0}", symbol)) { api.stopBot(symbol) }

    fun negotiateContract() =
        change(tr("New contract offered. Open the contracts to accept it.")) { docked { api.negotiateContract(symbol) } }

    private suspend fun <T> inOrbit(action: suspend () -> T): T {
        api.ensureOrbit(api.ship(symbol))
        return action()
    }

    private suspend fun <T> docked(action: suspend () -> T): T {
        api.ensureDocked(api.ship(symbol))
        return action()
    }

    private fun change(
        success: String,
        action: suspend () -> Unit,
    ) = act {
        action()
        success
    }

    private suspend fun fetch(): ShipState {
        val ship = api.ship(symbol)
        surveys = surveys.filter { it.expiration > clock.now() && it.symbol == ship.nav.waypointSymbol }
        val bot = api.bots().firstOrNull { it.shipSymbol == symbol }
        return ShipState(ship, surveys, bot, !ship.nav.isInTransit && api.waypoint(ship.nav.waypointSymbol).hasTrait(Trait.SHIPYARD))
    }

    companion object {
        const val JUMP_GATE = "JUMP_GATE"
    }
}

fun Loadable<ShipState>.systemOfShip() =
    (this as? Loadable.Ready)
        ?.value
        ?.ship
        ?.nav
        ?.systemSymbol
