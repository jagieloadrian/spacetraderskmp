package com.anjo.spacetraders.presentation

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import com.anjo.spacetraders.api.Agent
import com.anjo.spacetraders.api.Faction
import com.anjo.spacetraders.api.ServerStatus
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenColumn
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import kotlin.time.Clock

@Composable
fun HomeContent(
    status: Loadable<ServerStatus>,
    player: Loadable<Player>,
    onRetry: () -> Unit,
    onRegister: (String, String) -> Unit,
    onOpenWaypoint: (String) -> Unit,
    clock: Clock = Clock.System,
) {
    LoadableContent(player, onRetry) { current ->
        ScreenColumn {
            when (current) {
                is Player.Registered -> AgentSection(current.agent, onOpenWaypoint)
                is Player.Unregistered -> RegisterSection(current.factions, onRegister)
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
        Text(credits(agent.credits), style = MaterialTheme.typography.headlineMedium)
        Fact("Ships", agent.shipCount.toString())
        Fact("Faction", readable(agent.startingFaction))
        Fact("Headquarters", agent.headquarters)
        OutlinedButton(onClick = { onOpenWaypoint(agent.headquarters) }) { Text("Open headquarters") }
    }
}

@Composable
private fun RegisterSection(
    factions: List<Faction>,
    onRegister: (String, String) -> Unit,
) {
    var callsign by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val faction = factions.firstOrNull { it.symbol == chosen } ?: factions.firstOrNull()

    fun submit() {
        error = callsignError(callsign.trim())
        if (error == null && faction != null) onRegister(callsign.trim(), faction.symbol)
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
