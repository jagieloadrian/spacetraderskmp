package com.anjo.spacetraders.presentation

import androidx.lifecycle.viewModelScope
import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.StarSystem
import com.anjo.spacetraders.api.Waypoint
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

private const val PAGES_AT_ONCE = 3

data class GalaxyState(
    val systems: List<StarSystem>,
    val total: Int,
    val ships: List<Ship> = emptyList(),
)

@KoinViewModel
class GalaxyViewModel(
    private val api: GameApi,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<GalaxyState>>(Loadable.Loading)
    private var pages = 0

    val state: StateFlow<Loadable<GalaxyState>> = mutableState.asStateFlow()

    fun refresh() =
        load(mutableState) {
            pages = 0
            nextPages(GalaxyState(emptyList(), Int.MAX_VALUE, api.shipsOrNone()))
        }

    fun showMore() =
        perform {
            val current = (mutableState.value as? Loadable.Ready)?.value ?: return@perform null
            mutableState.value = Loadable.Ready(nextPages(current))
            null
        }

    private suspend fun nextPages(start: GalaxyState): GalaxyState {
        var state = start
        repeat(PAGES_AT_ONCE) {
            if (state.systems.size >= state.total) return state
            val page = api.systems(pages + 1)
            pages++
            state = state.copy(systems = (state.systems + page.data).distinctBy { it.symbol }, total = page.meta.total)
        }
        return state
    }
}

data class SystemState(
    val system: StarSystem,
    val waypoints: Map<String, Waypoint> = emptyMap(),
    val fleet: List<Ship> = emptyList(),
) {
    val ships = fleet.filter { it.nav.systemSymbol == system.symbol }
}

@KoinViewModel
class SystemViewModel(
    private val api: GameApi,
    @InjectedParam private val symbol: String?,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<SystemState>>(Loadable.Loading)

    val state: StateFlow<Loadable<SystemState>> = mutableState.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            load(mutableState) {
                val known = (mutableState.value as? Loadable.Ready)?.value
                val ships = api.shipsOrNone()
                val shown = known?.system?.symbol ?: symbol ?: ships.firstOrNull()?.nav?.systemSymbol ?: firstSystem()
                SystemState(known?.system ?: api.system(shown), known?.waypoints.orEmpty(), ships)
            }.join()
            loadWaypoints()
        }
    }

    fun send(
        ship: Ship,
        waypoint: String,
    ) = perform {
        api.ensureOrbit(ship)
        api.navigate(ship.symbol, waypoint)
        refresh()
        tr("{0} is flying to {1}", ship.symbol, waypoint)
    }

    private suspend fun firstSystem() =
        api
            .systems(1)
            .data
            .first()
            .symbol

    private suspend fun loadWaypoints() {
        val current = (mutableState.value as? Loadable.Ready)?.value ?: return
        if (current.waypoints.isNotEmpty()) return
        try {
            val found = api.waypoints(current.system.symbol).associateBy { it.symbol }
            mutableState.update { if (it is Loadable.Ready) Loadable.Ready(it.value.copy(waypoints = found)) else it }
        } catch (e: ApiException) {
            report(e.message.orEmpty())
        }
    }
}

private suspend fun GameApi.shipsOrNone() =
    try {
        ships()
    } catch (_: ApiException) {
        emptyList()
    }
