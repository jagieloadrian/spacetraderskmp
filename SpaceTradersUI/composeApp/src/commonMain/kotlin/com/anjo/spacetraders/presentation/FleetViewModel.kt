package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.ui.Loadable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FleetViewModel(
    private val api: GameApi,
) : GameViewModel() {
    private val mutableShips = MutableStateFlow<Loadable<List<Ship>>>(Loadable.Loading)

    val ships: StateFlow<Loadable<List<Ship>>> = mutableShips.asStateFlow()

    fun refresh() = load(mutableShips) { api.ships() }
}
