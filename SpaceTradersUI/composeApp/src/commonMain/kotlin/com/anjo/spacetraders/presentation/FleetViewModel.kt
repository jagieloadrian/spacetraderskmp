package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.annotation.KoinViewModel

data class FleetState(
    val ships: List<Ship>,
    val bots: List<Bot>,
) {
    val duties = ships.map { ship -> ShipDuty(ship, bots.firstOrNull { it.shipSymbol == ship.symbol }) }.sortedBy { it.urgency }
    val lostBots = bots.filter { bot -> ships.none { it.symbol == bot.shipSymbol } }
}

@KoinViewModel
class FleetViewModel(
    private val api: GameApi,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<FleetState>>(Loadable.Loading)

    val state: StateFlow<Loadable<FleetState>> = mutableState.asStateFlow()

    fun refresh() = load(mutableState, fetch = ::fetch)

    fun poll() = load(mutableState, isQuiet = true, ::fetch)

    private suspend fun fetch() = FleetState(api.ships(), api.bots())

    fun start(
        ship: String,
        task: String,
    ) = perform {
        api.startBot(ship, task)
        refresh()
        tr("{0} bot started on {1}", readable(task), ship)
    }

    fun stop(ship: String) =
        perform {
            api.stopBot(ship)
            refresh()
            tr("Bot stopped on {0}", ship)
        }
}
