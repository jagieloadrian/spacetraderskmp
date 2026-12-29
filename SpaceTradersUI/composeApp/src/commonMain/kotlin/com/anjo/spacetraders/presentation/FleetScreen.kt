package com.anjo.spacetraders.presentation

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
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.MessageState
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenList
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.readableInline
import com.anjo.spacetraders.ui.rememberRemaining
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
            MessageState("No ships", "Buy a ship at a waypoint with a shipyard. The system screen can list them.")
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
        Column(Modifier.padding(Spacing.medium)) {
            Text("${ship.symbol}, ${readableInline(ship.registration.role)}", style = MaterialTheme.typography.titleMedium)
            Text(navigationLabel(ship.nav, clock), style = MaterialTheme.typography.bodyLarge)
            Note("Cargo ${ship.cargo.units} of ${ship.cargo.capacity}, fuel ${ship.fuel.current} of ${ship.fuel.capacity}")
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
        nav.isDocked -> "Docked at ${nav.waypointSymbol}"
        nav.isInTransit && remaining.isPositive() -> "Flying to ${nav.route.destination.symbol}, ${formatRemaining(remaining)} left"
        nav.isInTransit -> "Arrived at ${nav.route.destination.symbol}"
        else -> "In orbit of ${nav.waypointSymbol}"
    }
}
