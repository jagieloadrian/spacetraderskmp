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
import com.anjo.spacetraders.api.ServerStatus
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.RainbowText
import com.anjo.spacetraders.ui.ScreenColumn
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import kotlin.time.Clock

private const val ACCOUNT_PAGE = "https://my.spacetraders.io"

@Composable
fun HomeContent(
    status: Loadable<ServerStatus>,
    player: Loadable<Player>,
    onRetry: () -> Unit,
    actions: HomeViewModel,
    onOpenWaypoint: (String) -> Unit,
    clock: Clock = Clock.System,
) {
    LoadableContent(player, onRetry) { current ->
        ScreenColumn {
            when (current) {
                is Player.Registered -> AgentSection(current.agent, onOpenWaypoint)
                is Player.Unregistered -> RegisterSection(current, actions)
                is Player.WithoutAccount -> AccountSection(actions::saveAccountToken)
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
