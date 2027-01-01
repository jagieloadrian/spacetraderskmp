package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipNav
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.ActionRow
import com.anjo.spacetraders.ui.Hologram
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.MessageState
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.PanelShape
import com.anjo.spacetraders.ui.ProgressBar
import com.anjo.spacetraders.ui.ScreenList
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.Spacecraft
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.StatusDot
import com.anjo.spacetraders.ui.StatusTag
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.panel
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import com.anjo.spacetraders.ui.reveal
import com.anjo.spacetraders.ui.tr
import com.anjo.spacetraders.ui.trGame
import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

private val REFRESH_INTERVAL = 10.seconds

@Composable
fun FleetContent(
    state: Loadable<FleetState>,
    actions: FleetViewModel,
    onOpenShip: (String) -> Unit,
    clock: Clock = Clock.System,
) {
    LaunchedEffect(actions) {
        while (true) {
            delay(REFRESH_INTERVAL)
            if (!actions.busy.value) actions.poll().join()
        }
    }
    LoadableContent(state, actions::refresh) { fleet ->
        var starting by remember { mutableStateOf<Ship?>(null) }
        if (fleet.ships.isEmpty()) {
            MessageState(tr("No ships"), tr("Buy a ship at a shipyard. The map can show the shipyards."))
        } else {
            ScreenList(fleet.duties, { it.ship.symbol }, header = lostBots(fleet, actions::stop)) { duty ->
                ShipCard(duty, clock, { onOpenShip(duty.ship.symbol) }, { starting = duty.ship }, { actions.stop(duty.ship.symbol) })
            }
        }
        starting?.let { ship -> BotDialog(ship, { actions.start(ship.symbol, it) }) { starting = null } }
    }
}

private fun lostBots(
    fleet: FleetState,
    onRemove: (String) -> Unit,
): (@Composable () -> Unit)? {
    if (fleet.lostBots.isEmpty()) return null
    return {
        Section(tr("Bots without a ship")) {
            fleet.lostBots.forEach { bot ->
                ItemRow(bot.shipSymbol, trGame(bot.status), leading = { StatusDot(Accent.red) }) {
                    OutlinedButton(onClick = { onRemove(bot.shipSymbol) }) { Text(tr("Remove bot")) }
                }
            }
        }
    }
}

@Composable
private fun ShipCard(
    duty: ShipDuty,
    clock: Clock,
    onClick: () -> Unit,
    onStartBot: () -> Unit,
    onStopBot: () -> Unit,
) {
    val ship = duty.ship
    Card(
        onClick,
        Modifier.fillMaxWidth().reveal().panel(MaterialTheme.colorScheme.surfaceContainer),
        shape = PanelShape,
        colors = CardDefaults.cardColors(Color.Transparent, MaterialTheme.colorScheme.onSurface),
    ) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    Text(ship.symbol, style = MaterialTheme.typography.titleMedium)
                    Note(readable(ship.registration.role))
                    if (duty.bot != null || !ship.nav.isInTransit) StatusTag(dutyLabel(duty, clock), duty.color)
                    if (duty.bot != null || ship.nav.isInTransit) NavigationTag(ship.nav, clock)
                }
                Hologram(Spacecraft.of(ship.frame.symbol), duty.color, readable(ship.registration.role))
            }
            Meter(tr("Fuel"), ship.fuel.current, ship.fuel.capacity, Accent.orange)
            Meter(tr("Cargo"), ship.cargo.units, ship.cargo.capacity, Accent.blue)
            ActionRow {
                FilledTonalButton(onClick = onClick) { Text(tr("Open the ship")) }
                when {
                    duty.bot?.active == true -> OutlinedButton(onClick = onStopBot) { Text(tr("Stop bot")) }
                    else -> OutlinedButton(onClick = onStartBot) { Text(tr("Start bot")) }
                }
            }
        }
    }
}

val ShipNav.color
    get() =
        when {
            isDocked -> Accent.green
            isInTransit -> Accent.magenta
            else -> Accent.blue
        }

@Composable
fun NavigationTag(
    nav: ShipNav,
    clock: Clock,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        StatusTag(navigationLabel(nav, clock), nav.color)
        if (nav.isInTransit) {
            val now = nav.route.arrival - rememberRemaining(nav.route.arrival, clock)
            nav.route.progress(now)?.let { ProgressBar(it, nav.color) }
        }
    }
}

@Composable
fun navigationLabel(
    nav: ShipNav,
    clock: Clock,
): String {
    val remaining = rememberRemaining(nav.route.arrival, clock)
    return when {
        nav.isDocked -> tr("Docked at {0}", nav.waypointSymbol)
        nav.isInTransit && remaining.isPositive() -> tr("Flying to {0}, {1} left", nav.route.destination.symbol, formatRemaining(remaining))
        nav.isInTransit -> tr("Arrived at {0}", nav.route.destination.symbol)
        else -> tr("In orbit of {0}", nav.waypointSymbol)
    }
}
