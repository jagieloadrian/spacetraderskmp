package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.RegistrationSettings
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BotsState(
    val bots: List<Bot>,
    val ships: List<Ship>,
    val registration: RegistrationSettings,
) {
    val idleShips = ships.filter { ship -> bots.none { it.shipSymbol == ship.symbol } }
}

class BotsViewModel(
    private val api: GameApi,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<BotsState>>(Loadable.Loading)

    val state: StateFlow<Loadable<BotsState>> = mutableState.asStateFlow()

    fun refresh() = load(mutableState) { BotsState(api.bots(), api.ships(), api.automaticRegistration()) }

    fun refreshBots() {
        val current = (mutableState.value as? Loadable.Ready)?.value ?: return
        load(mutableState) { current.copy(bots = api.bots()) }
    }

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

    fun setAutomaticRegistration(enabled: Boolean) =
        perform {
            api.setAutomaticRegistration(enabled)
            refresh()
            null
        }
}
