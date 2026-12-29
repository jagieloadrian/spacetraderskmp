package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.ServerStatus
import com.anjo.spacetraders.ui.Loadable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HomeViewModel(
    private val api: GameApi,
) : GameViewModel() {
    private val mutableStatus = MutableStateFlow<Loadable<ServerStatus>>(Loadable.Loading)

    val status: StateFlow<Loadable<ServerStatus>> = mutableStatus.asStateFlow()

    fun refresh() = load(mutableStatus) { api.status() }
}
