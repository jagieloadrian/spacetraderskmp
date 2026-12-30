package com.anjo.spacetraders.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Agent
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.Faction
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
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.StatusDot
import com.anjo.spacetraders.ui.StatusTag
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import com.anjo.spacetraders.ui.tr
import com.anjo.spacetraders.ui.trGame
import kotlin.time.Clock

private const val DASHBOARD_SHIPS = 8
private val EMBLEM = 44.dp
private val EMBLEM_COLORS = listOf(Accent.blue, Accent.magenta, Accent.green, Accent.orange, Accent.red, Accent.yellow)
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
    onOpenBots: () -> Unit,
    onOpenMap: () -> Unit,
    clock: Clock = Clock.System,
) {
    LoadableContent(player, onRetry) { current ->
        ScreenColumn {
            when (current) {
                is Player.Registered -> {
                    if (dashboard is Loadable.Ready) {
                        GuideSection(nextStep(dashboard.value), onOpenContracts, onOpenBots, onOpenMap)
                    }
                    AgentSection(current.agent, onOpenWaypoint)
                    when (dashboard) {
                        is Loadable.Ready -> {
                            FleetSection(dashboard.value, onOpenShip, clock)
                            dashboard.value.contract?.let { ContractSection(it, onOpenContracts, clock) }
                        }

                        is Loadable.Failed -> {
                            Note(tr("Fleet and contracts are not available: {0}", dashboard.message))
                        }

                        is Loadable.Loading -> {
                            Note(tr("Loading the fleet"))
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
                is Loadable.Failed -> Note(tr("Server status is not available: {0}", status.message))
                is Loadable.Loading -> Note(tr("Loading the server status"))
            }
        }
    }
}

@Composable
private fun GuideSection(
    step: NextStep,
    onOpenContracts: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenMap: () -> Unit,
) {
    Section(tr("What to do now")) {
        when (step) {
            NextStep.ACCEPT_CONTRACT -> {
                Text(tr("Accept the contract. You get a part of the payment at once and the rest after the delivery."))
                Button(onClick = onOpenContracts) { Text(tr("Show the contract")) }
            }

            NextStep.COLLECT_PAYMENT -> {
                Text(tr("Everything is delivered. Collect the payment for the contract."))
                Button(onClick = onOpenContracts) { Text(tr("Show the contract")) }
            }

            NextStep.START_BOT -> {
                Text(tr("One of your ships is idle. Give it a bot and it earns credits by itself, or fly it on your own from the map."))
                Button(onClick = onOpenBots) { Text(tr("Choose a bot")) }
                OutlinedButton(onClick = onOpenMap) { Text(tr("Open the map")) }
            }

            NextStep.BUY_SHIP -> {
                Text(tr("All ships are working. Buy another one to earn faster: choose a shipyard on the map."))
                Button(onClick = onOpenMap) { Text(tr("Open the map")) }
            }
        }
    }
}

@Composable
private fun AgentSection(
    agent: Agent,
    onOpenWaypoint: (String) -> Unit,
) {
    Section(tr("Agent {0}", agent.symbol)) {
        RainbowText(credits(agent.credits), MaterialTheme.typography.displaySmall)
        Fact(tr("Ships"), agent.shipCount.toString())
        Fact(tr("Faction"), readable(agent.startingFaction))
        Fact(tr("Headquarters"), agent.headquarters)
        OutlinedButton(onClick = { onOpenWaypoint(agent.headquarters) }) { Text(tr("Open headquarters")) }
    }
}

@Composable
private fun FleetSection(
    dashboard: Dashboard,
    onOpenShip: (String) -> Unit,
    clock: Clock,
) {
    val hidden = dashboard.ships.size - DASHBOARD_SHIPS
    Section(tr("Your ships")) {
        dashboard.ships.take(DASHBOARD_SHIPS).forEach { ship ->
            val bot = dashboard.bots.firstOrNull { it.shipSymbol == ship.symbol }
            ItemRow(
                ship.symbol,
                navigationLabel(ship.nav, clock),
                onClick = { onOpenShip(ship.symbol) },
                leading = { StatusDot(ship.nav.color) },
            ) {
                when {
                    bot == null -> Note(tr("No bot"))
                    bot.active -> StatusTag(tr("{0} bot", readable(bot.task)), Accent.green)
                    else -> StatusTag(tr("Bot stopped"), Accent.red)
                }
            }
        }
        if (hidden > 0) Note(tr("The fleet screen shows {0} more.", hidden))
    }
}

@Composable
private fun ContractSection(
    contract: Contract,
    onOpen: () -> Unit,
    clock: Clock,
) {
    Section(if (contract.accepted) tr("Current contract") else tr("Offered contract")) {
        contract.terms.deliver.forEach {
            Meter(readable(it.tradeSymbol), it.unitsFulfilled, it.unitsRequired, Accent.green)
            Note(tr("Deliver to {0}", it.destinationSymbol))
        }
        Fact(tr("Paid on fulfilment"), credits(contract.terms.payment.onFulfilled))
        Fact(tr("Time left"), formatRemaining(rememberRemaining(contract.terms.deadline, clock)))
        OutlinedButton(onClick = onOpen) { Text(tr("Open contracts")) }
    }
}

@Composable
private fun AccountSection(onSave: (String) -> Unit) {
    val token = rememberTextFieldState()
    val filled = token.text.isNotBlank()
    val browser = LocalUriHandler.current

    Section(tr("Connect your game account")) {
        Note(
            tr(
                "Create a free account at my.spacetraders.io, generate an account token and paste it here. It stays on this computer.",
            ),
        )
        OutlinedButton(onClick = { browser.openUri(ACCOUNT_PAGE) }) { Text("Open my.spacetraders.io") }
        OutlinedSecureTextField(
            state = token,
            label = { Text(tr("Account token")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            onKeyboardAction = { if (filled) onSave(token.text.toString()) },
        )
        Button(onClick = { onSave(token.text.toString()) }, enabled = filled) { Text(tr("Save token")) }
    }
}

@Composable
private fun RegisterSection(
    player: Player.Unregistered,
    actions: HomeViewModel,
) {
    val factions = player.factions
    var callsign by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val faction = factions.firstOrNull { it.symbol == chosen } ?: factions.firstOrNull()
    val error = callsignError(callsign.trim()).takeIf { submitted }

    fun submit() {
        submitted = true
        if (callsignError(callsign.trim()) == null && faction != null) actions.register(callsign.trim(), faction.symbol)
    }

    Section(tr("Start a new game")) {
        Note(tr("You lead a space company. You start with two ships, credits and a first contract."))
        OutlinedTextField(
            value = callsign,
            onValueChange = { callsign = it },
            label = { Text(tr("Name of your company")) },
            isError = error != null,
            supportingText = { Text(error ?: tr("From 3 to 14 letters or digits, without spaces")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        if (faction == null) {
            Text(tr("No faction is recruiting now"), color = MaterialTheme.colorScheme.error)
        } else {
            Button(onClick = ::submit) { Text(tr("Start as {0}", faction.name)) }
        }
        if (player.canChangeToken) TextButton(onClick = actions::changeAccountToken) { Text(tr("Change account token")) }
    }
    if (faction != null) {
        Section(tr("Choose a faction")) {
            Note(
                tr(
                    "The faction decides where you start and who gives you contracts. It gives no bonus, so choose the one you like.",
                ),
            )
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                factions.forEachIndexed { index, it ->
                    FactionCard(it, EMBLEM_COLORS[index % EMBLEM_COLORS.size], it == faction) { chosen = it.symbol }
                }
            }
        }
    }
}

@Composable
private fun FactionCard(
    faction: Faction,
    color: Color,
    selected: Boolean,
    onChoose: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, border, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onChoose)
            .padding(Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(EMBLEM).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Text(faction.name.removePrefix("The ").take(1), color = Color.Black, style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.weight(1f)) {
            Text(faction.name, style = MaterialTheme.typography.titleMedium)
            Text(trGame(faction.description), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ServerSection(
    server: ServerStatus,
    clock: Clock,
) {
    Section(tr("Next server reset")) {
        Text(
            formatRemaining(rememberRemaining(server.serverResets.next, clock)),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(tr("A reset removes all agents, ships and credits."), style = MaterialTheme.typography.bodyLarge)
        Note(tr("Game version {0}, last reset {1}", server.version, server.resetDate))
    }
}
