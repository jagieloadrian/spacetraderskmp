package com.anjo.spacetraders.presentation

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.anjo.spacetraders.api.Agent
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.ServerStatus
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.RainbowText
import com.anjo.spacetraders.ui.ScreenColumn
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.StatusDot
import com.anjo.spacetraders.ui.StatusTag
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import kotlin.time.Clock

private const val DASHBOARD_SHIPS = 8
private const val ACCOUNT_PAGE = "https://my.spacetraders.io"

@Composable
fun HomeContent(
    status: Loadable<ServerStatus>,
    player: Loadable<Player>,
    dashboard: Loadable<Dashboard>,
    onRetry: () -> Unit,
    actions: HomeViewModel,
    onOpenWaypoint: (String) -> Unit,
    onOpenShip: (String) -> Unit,
    onOpenContracts: () -> Unit,
    clock: Clock = Clock.System,
) {
    LoadableContent(player, onRetry) { current ->
        ScreenColumn {
            when (current) {
                is Player.Registered -> {
                    AgentSection(current.agent, onOpenWaypoint)
                    when (dashboard) {
                        is Loadable.Ready -> {
                            FleetSection(dashboard.value, onOpenShip, clock)
                            dashboard.value.contract?.let { ContractSection(it, onOpenContracts, clock) }
                        }

                        is Loadable.Failed -> {
                            Note("Fleet and contracts are not available: ${dashboard.message}")
                        }

                        is Loadable.Loading -> {
                            Note("Loading the fleet")
                        }
                    }
                }

                is Player.Unregistered -> {
                    RegisterSection(current, actions)
                }

                is Player.WithoutAccount -> {
                    AccountSection(actions::saveAccountToken)
                }
            }
            when (status) {
                is Loadable.Ready -> ServerSection(status.value, clock)
                is Loadable.Failed -> Note("Server status is not available: ${status.message}")
                is Loadable.Loading -> Note("Loading the server status")
            }
        }
    }
}

@Composable
private fun AgentSection(
    agent: Agent,
    onOpenWaypoint: (String) -> Unit,
) {
    Section("Agent ${agent.symbol}") {
        RainbowText(credits(agent.credits), MaterialTheme.typography.displaySmall)
        Fact("Ships", agent.shipCount.toString())
        Fact("Faction", readable(agent.startingFaction))
        Fact("Headquarters", agent.headquarters)
        OutlinedButton(onClick = { onOpenWaypoint(agent.headquarters) }) { Text("Open headquarters") }
    }
}

@Composable
private fun FleetSection(
    dashboard: Dashboard,
    onOpenShip: (String) -> Unit,
    clock: Clock,
) {
    val hidden = dashboard.ships.size - DASHBOARD_SHIPS
    Section("Your ships") {
        dashboard.ships.take(DASHBOARD_SHIPS).forEach { ship ->
            val bot = dashboard.bots.firstOrNull { it.shipSymbol == ship.symbol }
            ItemRow(
                ship.symbol,
                navigationLabel(ship.nav, clock),
                onClick = { onOpenShip(ship.symbol) },
                leading = { StatusDot(ship.nav.color) },
            ) {
                when {
                    bot == null -> Note("No bot")
                    bot.active -> StatusTag("${readable(bot.task)} bot", Accent.green)
                    else -> StatusTag("Bot stopped", Accent.red)
                }
            }
        }
        if (hidden > 0) Note("The fleet screen shows $hidden more.")
    }
}

@Composable
private fun ContractSection(
    contract: Contract,
    onOpen: () -> Unit,
    clock: Clock,
) {
    Section(if (contract.accepted) "Current contract" else "Offered contract") {
        contract.terms.deliver.forEach {
            Meter(readable(it.tradeSymbol), it.unitsFulfilled, it.unitsRequired, Accent.green)
            Note("Deliver to ${it.destinationSymbol}")
        }
        Fact("Paid on fulfilment", credits(contract.terms.payment.onFulfilled))
        Fact("Time left", formatRemaining(rememberRemaining(contract.terms.deadline, clock)))
        OutlinedButton(onClick = onOpen) { Text("Open contracts") }
    }
}

@Composable
private fun AccountSection(onSave: (String) -> Unit) {
    val token = rememberTextFieldState()
    val filled = token.text.isNotBlank()
    val browser = LocalUriHandler.current

    Section("Connect your game account") {
        Note(
            "Create a free account at my.spacetraders.io, generate an account token there and paste it here. The app stores it only on this computer.",
        )
        OutlinedButton(onClick = { browser.openUri(ACCOUNT_PAGE) }) { Text("Open my.spacetraders.io") }
        OutlinedSecureTextField(
            state = token,
            label = { Text("Account token") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            onKeyboardAction = { if (filled) onSave(token.text.toString()) },
        )
        Button(onClick = { onSave(token.text.toString()) }, enabled = filled) { Text("Save token") }
    }
}

@Composable
private fun RegisterSection(
    player: Player.Unregistered,
    actions: HomeViewModel,
) {
    val factions = player.factions
    var callsign by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val faction = factions.firstOrNull { it.symbol == chosen } ?: factions.firstOrNull()

    fun submit() {
        error = callsignError(callsign.trim())
        if (error == null && faction != null) actions.register(callsign.trim(), faction.symbol)
    }

    Section("Register an agent") {
        Note("You have no agent in the current server reset. The agent starts with a ship, credits and a first contract.")
        OutlinedTextField(
            value = callsign,
            onValueChange = { callsign = it },
            label = { Text("Callsign") },
            isError = error != null,
            supportingText = { Text(error ?: "From 3 to 14 characters, unique in the game") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        if (faction == null) {
            Text("No faction is recruiting now", color = MaterialTheme.colorScheme.error)
        } else {
            Fact("Faction", faction.name)
            Note(faction.description)
            OutlinedButton(onClick = { choosing = true }) { Text("Change faction") }
            Button(onClick = ::submit) { Text("Register agent") }
        }
        if (player.canChangeToken) TextButton(onClick = actions::changeAccountToken) { Text("Change account token") }
    }
    if (choosing) {
        ChoiceDialog(
            "Choose a faction",
            factions.map { Choice(it.symbol, it.name, it.description) },
            "No faction matches the filter",
            onChoose = { chosen = it },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun ServerSection(
    server: ServerStatus,
    clock: Clock,
) {
    Section("Next server reset") {
        Text(
            formatRemaining(rememberRemaining(server.serverResets.next, clock)),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text("A reset removes all agents, ships and credits.", style = MaterialTheme.typography.bodyLarge)
        Note("Game version ${server.version}, last reset ${server.resetDate}")
    }
}
