package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenColumn
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.StatusDot
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.readableInline
import com.anjo.spacetraders.ui.tr
import com.anjo.spacetraders.ui.trGame
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private val REFRESH_INTERVAL = 10.seconds

private fun tasks() =
    listOf(
        Choice("CONTRACTS", tr("Contracts"), tr("Accepts contracts, buys or mines the goods and delivers them. Needs a cargo hold.")),
        Choice("MINING", tr("Mining"), tr("Extracts ore, delivers it to a contract or sells it. Needs a mining laser and a cargo hold.")),
        Choice(
            "TRADING",
            tr("Trading"),
            tr("Buys goods where they are cheap and sells them for more. A ship without a cargo hold records prices."),
        ),
    )

@Composable
fun BotsContent(
    state: Loadable<BotsState>,
    actions: BotsViewModel,
) {
    LaunchedEffect(actions) {
        while (true) {
            delay(REFRESH_INTERVAL)
            actions.refreshBots()
        }
    }
    LoadableContent(state, actions::refresh) { current ->
        var starting by remember { mutableStateOf<String?>(null) }
        ScreenColumn {
            Section(tr("Working ships")) {
                if (current.bots.isEmpty()) Note(tr("No bot is running. Choose a ship and start one."))
                current.bots.forEach { bot ->
                    ItemRow(
                        "${bot.shipSymbol}, ${readableInline(bot.task)}",
                        if (bot.active) trGame(bot.status) else tr("Stopped. {0}", trGame(bot.status)),
                        leading = { StatusDot(if (bot.active) Accent.green else Accent.red) },
                    ) {
                        OutlinedButton(onClick = { actions.stop(bot.shipSymbol) }) {
                            Text(if (bot.active) tr("Stop bot") else tr("Remove bot"))
                        }
                    }
                }
            }
            Section(tr("Ships without a bot")) {
                if (current.idleShips.isEmpty()) Note(tr("Every ship has a bot."))
                current.idleShips.forEach { ship ->
                    ItemRow(ship.symbol, tr("{0}, cargo hold for {1} units", readable(ship.registration.role), ship.cargo.capacity)) {
                        FilledTonalButton(onClick = { starting = ship.symbol }) { Text(tr("Start bot")) }
                    }
                }
            }
            RegistrationSection(current.registration.enabled, actions::setAutomaticRegistration)
        }
        starting?.let { ship ->
            ChoiceDialog(
                tr("Choose a task for {0}", ship),
                tasks(),
                tr("No task matches the filter"),
                { actions.start(ship, it) },
            ) { starting = null }
        }
    }
}

@Composable
private fun RegistrationSection(
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Section(tr("After a server reset")) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(enabled, role = Role.Switch, onValueChange = onChange),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Register the agent again"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(enabled, onCheckedChange = null)
        }
        Note(tr("The new agent keeps the callsign and faction. Bots of the first ships continue their tasks."))
    }
}
