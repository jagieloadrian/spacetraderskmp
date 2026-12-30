package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Page
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.StarSystem
import com.anjo.spacetraders.api.SystemWaypoint
import com.anjo.spacetraders.ui.Loadable
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SystemsViewModel(
    private val api: GameApi,
) : GameViewModel() {
    private val mutablePage = MutableStateFlow<Loadable<Page<StarSystem>>>(Loadable.Loading)
    private var number = 1
    private var loading: Job? = null

    val page: StateFlow<Loadable<Page<StarSystem>>> = mutablePage.asStateFlow()

    fun refresh() = show(number)

    fun show(page: Int) {
        number = page
        loading?.cancel()
        loading = load(mutablePage) { api.systems(page) }
    }
}

data class SystemState(
    val system: StarSystem,
    val trait: String? = null,
    val visible: List<SystemWaypoint> = system.waypoints,
    val ships: List<Ship> = emptyList(),
)

class SystemViewModel(
    private val api: GameApi,
    private val symbol: String,
) : GameViewModel() {
    private val mutableState = MutableStateFlow<Loadable<SystemState>>(Loadable.Loading)

    val state: StateFlow<Loadable<SystemState>> = mutableState.asStateFlow()

    fun refresh() = load(mutableState) { SystemState(api.system(symbol), ships = ownShips()) }

    private suspend fun ownShips() =
        try {
            api.ships().filter { it.nav.systemSymbol == symbol }
        } catch (_: ApiException) {
            emptyList()
        }

    fun showTrait(trait: String?) =
        perform {
            val current = (mutableState.value as? Loadable.Ready)?.value ?: return@perform null
            val symbols = trait?.let { api.waypointsWithTrait(symbol, it).map { waypoint -> waypoint.symbol }.toSet() }
            val visible = current.system.waypoints.filter { symbols == null || it.symbol in symbols }
            mutableState.value = Loadable.Ready(current.copy(trait = trait, visible = visible))
            null
        }
}
