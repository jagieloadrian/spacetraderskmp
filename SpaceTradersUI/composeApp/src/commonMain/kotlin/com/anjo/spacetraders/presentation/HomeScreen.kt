package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.anjo.spacetraders.api.ServerStatus
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.rememberRemaining
import kotlin.time.Clock

@Composable
fun HomeScreen(
    status: Loadable<ServerStatus>,
    onRetry: () -> Unit,
    clock: Clock = Clock.System,
) {
    LoadableContent(status, onRetry) { server ->
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            ServerCard(server, clock)
        }
    }
}

@Composable
fun ServerCard(
    server: ServerStatus,
    clock: Clock,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(
                "Next server reset",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                formatRemaining(rememberRemaining(server.serverResets.next, clock)),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                "A reset removes all agents, ships and credits. ${server.status}.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                "Game version ${server.version}, last reset ${server.resetDate}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
