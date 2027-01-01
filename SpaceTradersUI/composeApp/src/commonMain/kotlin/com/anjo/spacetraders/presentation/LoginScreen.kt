package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.ui.LanguageMenu
import com.anjo.spacetraders.ui.RainbowText
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.tr
import org.jetbrains.compose.resources.painterResource
import spacetradersui.composeapp.generated.resources.Res
import spacetradersui.composeapp.generated.resources.spaceship

@Composable
fun LoginScreen(
    state: LoginState,
    requiresAccount: Boolean,
    onSignIn: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.group),
        verticalArrangement = Arrangement.spacedBy(Spacing.field, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(Res.drawable.spaceship),
            contentDescription = null,
            modifier = Modifier.size(96.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RainbowText(
            "Space Traders",
            MaterialTheme.typography.displaySmall.copy(textAlign = TextAlign.Center),
            Modifier.semantics { heading() },
        )
        Text(
            if (requiresAccount) {
                tr("Sign in with your account to command your fleet.")
            } else {
                tr("Local mode. The server signs you in as its local user.")
            },
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 480.dp),
        )
        if (state.inProgress) {
            CircularProgressIndicator()
            Text(tr("Waiting for the sign-in page"), style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = onCancel) { Text(tr("Cancel")) }
        } else {
            Button(onClick = onSignIn) { Text(if (requiresAccount) tr("Sign in") else tr("Start")) }
        }
        LanguageMenu()
        state.error?.let {
            Text(
                tr("Could not sign in: {0}", it),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 480.dp),
            )
        }
    }
}
