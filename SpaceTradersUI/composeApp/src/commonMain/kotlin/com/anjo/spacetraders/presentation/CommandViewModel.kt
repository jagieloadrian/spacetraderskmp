package com.anjo.spacetraders.presentation

import androidx.lifecycle.viewModelScope
import com.anjo.spacetraders.api.Agent
import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.CargoItem
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.TradingPlace
import com.anjo.spacetraders.ui.ARRIVAL_CHECK
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val REFRESH_INTERVAL = 15.seconds
private val ARRIVAL_MARGIN = 1.seconds

private val MARKETS_LIFETIME = 10.minutes

private data class Markets(
    val places: List<TradingPlace>,
    val readAt: Instant,
)

data class Dashboard(
    val ships: List<Ship>,
    val bots: List<Bot>,
    val contract: Contract?,
)

data class Cargo(
    val item: CargoItem,
    val carrier: Ship,
    val buyer: TradingPlace?,
    val isOrdered: Boolean,
)

data class Command(
    val agent: Agent,
    val dashboard: Dashboard,
    val places: List<TradingPlace>? = null,
    val earned: Long = 0,
) {
    val step = nextStep(dashboard, agent.headquarters, places)
    val fleet =
        dashboard.ships
            .map { ship ->
                ShipDuty(ship, dashboard.bots.firstOrNull { it.shipSymbol == ship.symbol })
            }.sortedBy { it.urgency }
    val workingBots = fleet.count { it.bot?.active == true }
    val ordered =
        dashboard.contract
            ?.terms
            ?.deliver
            .orEmpty()
            .filter { it.unitsLeft > 0 }
            .map { it.tradeSymbol }
            .toSet()
    val goods =
        dashboard.ships
            .flatMap { ship -> ship.cargo.inventory.map { ship to it } }
            .groupBy { (_, item) -> item.symbol }
            .map { (symbol, loads) ->
                val (carrier, item) = loads.maxBy { (_, item) -> item.units }
                val total = item.copy(units = loads.sumOf { (_, item) -> item.units })
                Cargo(total, carrier, places?.nearest(carrier) { symbol in it.buys }, symbol in ordered)
            }.sortedByDescending { it.item.units }
}

data class ShipDuty(
    val ship: Ship,
    val bot: Bot?,
) {
    val urgency =
        when {
            bot?.active == false -> 0
            bot != null -> 3
            ship.nav.isInTransit -> 2
            else -> 1
        }
}

@KoinViewModel
class CommandViewModel(
    private val api: GameApi,
    private val clock: Clock = Clock.System,
) : GameViewModel() {
    private val mutableCommand = MutableStateFlow<Command?>(null)
    private val mutableActions = MutableStateFlow(0)
    private val markets = mutableMapOf<String, Markets>()
    private val reloads = MutableStateFlow(0)
    private var start: Agent? = null
    private var isFailing = false

    val command: StateFlow<Command?> = mutableCommand.asStateFlow()
    val actions: StateFlow<Int> = mutableActions.asStateFlow()

    init {
        viewModelScope.launch {
            combine(api.changes, reloads) { changes, reloads -> changes + reloads }.collectLatest {
                while (true) {
                    refresh()
                    delay(untilRefresh())
                }
            }
        }
    }

    fun reload() = reloads.update { it + 1 }

    fun accept(contract: Contract) = act(tr("Contract accepted")) { api.acceptContract(contract.id) }

    fun collect(contract: Contract) = act(tr("Contract fulfilled")) { api.fulfillContract(contract.id) }

    fun deliver(step: NextStep.Deliver) =
        act(tr("Delivered {0} units", minOf(step.delivery.unitsLeft, step.ship.cargo.unitsOf(step.delivery.tradeSymbol)))) {
            api.deliverFrom(step.ship, step.contract, step.delivery)
        }

    fun send(
        ship: Ship,
        waypoint: String,
    ) = act(tr("{0} is flying to {1}", ship.symbol, waypoint)) {
        api.ensureOrbit(ship)
        api.navigate(ship.symbol, waypoint)
    }

    fun askForContract(ship: Ship) =
        act(tr("New contract offered")) {
            api.ensureDocked(ship)
            api.negotiateContract(ship.symbol)
        }

    fun startBot(
        ship: String,
        task: String,
    ) = act(tr("{0} bot started on {1}", readable(task), ship)) { api.startBot(ship, task) }

    private fun act(
        success: String,
        action: suspend () -> Unit,
    ) = perform {
        action()
        mutableActions.update { it + 1 }
        success
    }

    private fun untilRefresh() =
        mutableCommand.value
            ?.dashboard
            ?.ships
            .orEmpty()
            .filter { it.nav.isInTransit }
            .minOfOrNull { it.nav.route.arrival - clock.now() + ARRIVAL_MARGIN }
            ?.let { if (it > Duration.ZERO) it.coerceIn(ARRIVAL_MARGIN, REFRESH_INTERVAL) else ARRIVAL_CHECK }
            ?: REFRESH_INTERVAL

    private suspend fun refresh() {
        try {
            val agent = currentAgent() ?: return
            val dashboard = Dashboard(api.ships(), api.bots(), currentContract(api.contracts(), clock.now()))
            val systems = dashboard.ships.map { it.nav.systemSymbol }.distinct()
            mutableCommand.value = Command(agent, dashboard, placesIn(systems), agent.credits - (start ?: agent).credits)
            val old = systems.filter { system -> markets[system]?.takeIf { clock.now() - it.readAt < MARKETS_LIFETIME } == null }
            old.forEach { markets[it] = Markets(api.tradingPlaces(it), clock.now()) }
            if (old.isNotEmpty()) mutableCommand.update { it?.copy(places = placesIn(systems)) }
            isFailing = false
        } catch (e: ApiException) {
            if (!isFailing) report(e.message.orEmpty())
            isFailing = true
        }
    }

    private suspend fun currentAgent(): Agent? {
        val agent =
            try {
                api.myAgent()
            } catch (e: ApiException) {
                if (!e.isNotFound) throw e
                null
            }
        if (agent == null) mutableCommand.value = null
        if (agent?.symbol != start?.symbol || agent?.headquarters != start?.headquarters) {
            start = agent
            markets.clear()
        }
        return agent
    }

    private fun placesIn(systems: List<String>) = systems.takeIf { markets.keys.containsAll(it) }?.flatMap { markets.getValue(it).places }
}
