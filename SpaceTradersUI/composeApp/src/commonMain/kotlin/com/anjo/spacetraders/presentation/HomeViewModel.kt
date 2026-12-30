package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.Agent
import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.Faction
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.RegisterRequest
import com.anjo.spacetraders.api.ServerStatus
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

data class Dashboard(
    val ships: List<Ship>,
    val bots: List<Bot>,
    val contract: Contract?,
)

enum class NextStep {
    ACCEPT_CONTRACT,
    COLLECT_PAYMENT,
    START_BOT,
    BUY_SHIP,
}

fun nextStep(dashboard: Dashboard): NextStep {
    val contract = dashboard.contract
    val working = dashboard.bots.filter { it.active }.map { it.shipSymbol }
    return when {
        contract != null && !contract.accepted -> NextStep.ACCEPT_CONTRACT
        contract != null && contract.terms.deliver.none { it.unitsLeft > 0 } -> NextStep.COLLECT_PAYMENT
        dashboard.ships.any { it.symbol !in working } -> NextStep.START_BOT
        else -> NextStep.BUY_SHIP
    }
}

fun callsignError(callsign: String): String? =
    when {
        callsign.length !in CALLSIGN_LENGTH -> tr("Use from {0} to {1} characters", CALLSIGN_LENGTH.first, CALLSIGN_LENGTH.last)
        !CALLSIGN.matches(callsign) -> tr("Use letters, digits, hyphens and underscores")
        else -> null
    }

fun currentContract(
    contracts: List<Contract>,
    now: Instant,
) = contracts
    .filter { !it.fulfilled && it.terms.deadline > now }
    .maxByOrNull { it.accepted }

class HomeViewModel(
    private val api: GameApi,
    private val clock: Clock = Clock.System,
) : GameViewModel() {
    private val mutableStatus = MutableStateFlow<Loadable<ServerStatus>>(Loadable.Loading)
    private val mutablePlayer = MutableStateFlow<Loadable<Player>>(Loadable.Loading)
    private val mutableDashboard = MutableStateFlow<Loadable<Dashboard>>(Loadable.Loading)

    val status: StateFlow<Loadable<ServerStatus>> = mutableStatus.asStateFlow()
    val player: StateFlow<Loadable<Player>> = mutablePlayer.asStateFlow()
    val dashboard: StateFlow<Loadable<Dashboard>> = mutableDashboard.asStateFlow()

    fun refresh() {
        load(mutableStatus) { api.status() }
        loadPlayer()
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

    fun changeAccountToken() {
        mutablePlayer.value = Loadable.Ready(Player.WithoutAccount)
    }

    private fun loadPlayer() =
        load(mutablePlayer) {
            fetchPlayer().also { if (it is Player.Registered) load(mutableDashboard) { fetchDashboard() } }
        }

    private suspend fun fetchDashboard() = Dashboard(api.ships(), api.bots(), currentContract(api.contracts(), clock.now()))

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
