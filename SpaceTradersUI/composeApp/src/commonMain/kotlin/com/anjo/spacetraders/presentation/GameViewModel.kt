package com.anjo.spacetraders.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.ui.Loadable
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

suspend fun GameApi.ensureOrbit(ship: Ship) {
    if (ship.nav.isDocked) orbit(ship.symbol)
}

suspend fun GameApi.automatedShips() = bots().filter { it.active }.map { it.shipSymbol }.toSet()

suspend fun GameApi.ensureDocked(ship: Ship) {
    if (!ship.nav.isDocked) dock(ship.symbol)
}

private const val NOT_FOUND = 404

val ApiException.isNotFound get() = status == NOT_FOUND

abstract class GameViewModel : ViewModel() {
    private val mutableBusy = MutableStateFlow(false)
    private val loads = mutableMapOf<Any, Job>()
    private val messageChannel = Channel<String>(Channel.BUFFERED)

    val busy: StateFlow<Boolean> = mutableBusy.asStateFlow()
    val messages = messageChannel.receiveAsFlow()

    protected fun <T> load(
        target: MutableStateFlow<Loadable<T>>,
        isQuiet: Boolean = false,
        fetch: suspend () -> T,
    ): Job {
        loads[target]?.cancel()
        val job =
            viewModelScope.launch {
                if (target.value is Loadable.Failed) target.value = Loadable.Loading
                try {
                    target.value = Loadable.Ready(fetch())
                } catch (e: ApiException) {
                    when {
                        target.value !is Loadable.Ready || e.isNotFound -> target.value = Loadable.Failed(e.message.orEmpty())
                        !isQuiet -> report(e.message.orEmpty())
                    }
                }
            }
        loads[target] = job
        return job
    }

    protected suspend fun report(message: String) = messageChannel.send(message)

    protected fun perform(action: suspend () -> String?) {
        if (!mutableBusy.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                action()?.let { messageChannel.send(it) }
            } catch (e: ApiException) {
                messageChannel.send(e.message.orEmpty())
            } finally {
                mutableBusy.value = false
            }
        }
    }
}
