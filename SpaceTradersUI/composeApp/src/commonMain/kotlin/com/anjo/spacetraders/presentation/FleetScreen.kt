package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipNav
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.MessageState
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ProgressBar
import com.anjo.spacetraders.ui.ScreenList
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.StatusTag
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import com.anjo.spacetraders.ui.tr
import kotlin.time.Clock

@Composable
fun FleetContent(
    ships: Loadable<List<Ship>>,
    onRetry: () -> Unit,
    onOpenShip: (String) -> Unit,
    clock: Clock = Clock.System,
) {
    LoadableContent(ships, onRetry) { fleet ->
        if (fleet.isEmpty()) {
            MessageState(tr("No ships"), tr("Buy a ship at a shipyard. The map can show the shipyards."))
        } else {
            ScreenList(fleet, { it.symbol }) { ship -> ShipCard(ship, clock) { onOpenShip(ship.symbol) } }
        }
    }
}

@Composable
private fun ShipCard(
    ship: Ship,
    clock: Clock,
    onClick: () -> Unit,
) {
    Card(
        onClick,
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(ship.symbol, style = MaterialTheme.typography.titleMedium)
            Note(readable(ship.registration.role))
            NavigationTag(ship.nav, clock)
            Meter(tr("Fuel"), ship.fuel.current, ship.fuel.capacity, Accent.orange)
            Meter(tr("Cargo"), ship.cargo.units, ship.cargo.capacity, Accent.blue)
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
