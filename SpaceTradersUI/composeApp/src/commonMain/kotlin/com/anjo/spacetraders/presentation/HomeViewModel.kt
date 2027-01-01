package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.Agent
import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.Faction
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.RegisterRequest
import com.anjo.spacetraders.api.RegistrationSettings
import com.anjo.spacetraders.api.ServerStatus
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Clock
import kotlin.time.Instant

private const val NOT_FOUND = 404
private val CALLSIGN_LENGTH = 3..14
private val CALLSIGN = Regex("[A-Za-z0-9_-]+")

sealed interface Player {
    data class Registered(
        val agent: Agent,
    ) : Player

    data class Unregistered(
        val factions: List<Faction>,
        val canChangeToken: Boolean = false,
    ) : Player

    data object WithoutAccount : Player
}

fun callsignError(callsign: String): String? =
    when {
        callsign.length !in CALLSIGN_LENGTH -> tr("Use from {0} to {1} characters", CALLSIGN_LENGTH.first, CALLSIGN_LENGTH.last)
        !CALLSIGN.matches(callsign) -> tr("Use letters, digits, hyphens and underscores")
        else -> null
    }

val Contract.nextDeadline get() = if (accepted) terms.deadline else deadlineToAccept ?: terms.deadline

fun currentContract(
    contracts: List<Contract>,
    now: Instant,
) = contracts
    .filter { !it.fulfilled && it.terms.deadline > now && it.nextDeadline > now }
    .maxByOrNull { it.accepted }

@KoinViewModel
class HomeViewModel(
    private val api: GameApi,
) : GameViewModel() {
    private val mutableStatus = MutableStateFlow<Loadable<ServerStatus>>(Loadable.Loading)
    private val mutablePlayer = MutableStateFlow<Loadable<Player>>(Loadable.Loading)
    private val mutableRegistration = MutableStateFlow<Loadable<RegistrationSettings>>(Loadable.Loading)

    val status: StateFlow<Loadable<ServerStatus>> = mutableStatus.asStateFlow()
    val player: StateFlow<Loadable<Player>> = mutablePlayer.asStateFlow()
    val registration: StateFlow<Loadable<RegistrationSettings>> = mutableRegistration.asStateFlow()

    fun refresh() {
        load(mutableStatus) { api.status() }
        loadPlayer()
    }

    fun follow(agent: String?) {
        val shown = (mutablePlayer.value as? Loadable.Ready)?.value ?: return
        if ((shown as? Player.Registered)?.agent?.symbol != agent) refresh()
    }

    fun register(
        callsign: String,
        faction: String,
    ) = perform {
        api.register(RegisterRequest(callsign.uppercase(), faction))
        loadPlayer()
        tr("Agent {0} is registered", callsign.uppercase())
    }

    fun saveAccountToken(token: String) =
        perform {
            api.saveAccountToken(token)
            loadPlayer()
            null
        }

    fun setAutomaticRegistration(enabled: Boolean) =
        perform {
            api.setAutomaticRegistration(enabled)
            load(mutableRegistration) { api.automaticRegistration() }
            null
        }

    fun changeAccountToken() {
        mutablePlayer.value = Loadable.Ready(Player.WithoutAccount)
    }

    private fun loadPlayer() =
        load(mutablePlayer) {
            fetchPlayer().also { if (it is Player.Registered) load(mutableRegistration) { api.automaticRegistration() } }
        }

    private suspend fun fetchPlayer(): Player =
        try {
            Player.Registered(api.myAgent())
        } catch (e: ApiException) {
            if (e.status != NOT_FOUND) throw e
            val token = api.accountToken()
            if (token.editable && !token.configured) {
                Player.WithoutAccount
            } else {
                Player.Unregistered(api.factions().filter { it.isRecruiting }, token.editable)
            }
        }
}
