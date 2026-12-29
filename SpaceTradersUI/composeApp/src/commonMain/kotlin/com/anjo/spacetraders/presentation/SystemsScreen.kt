package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import com.anjo.spacetraders.api.Page
import com.anjo.spacetraders.api.StarSystem
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenList
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.formatNumber
import com.anjo.spacetraders.ui.readable

private val SYSTEM_SYMBOL = Regex("[A-Z0-9]+-[A-Z0-9]+")

@Composable
fun SystemsContent(
    page: Loadable<Page<StarSystem>>,
    onShowPage: (Int) -> Unit,
    onRetry: () -> Unit,
    onOpen: (String) -> Unit,
) {
    LoadableContent(page, onRetry) { current ->
        ScreenList(current.data, { it.symbol }, header = { SystemsHeader(current, onShowPage, onOpen) }) { system ->
            ItemRow(
                system.symbol,
                "${readable(system.type)} at ${system.x}, ${system.y}, ${system.waypoints.size} waypoints",
                onClick = { onOpen(system.symbol) },
            )
        }
    }
}

@Composable
private fun SystemsHeader(
    page: Page<StarSystem>,
    onShowPage: (Int) -> Unit,
    onOpen: (String) -> Unit,
) {
    var symbol by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }

    fun open() {
        val normalized = symbol.trim().uppercase()
        error = !SYSTEM_SYMBOL.matches(normalized)
        if (!error) onOpen(normalized)
    }

    Section("Find a system") {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = symbol,
                onValueChange = { symbol = it },
                modifier = Modifier.weight(1f),
                label = { Text("System symbol") },
                isError = error,
                supportingText = { Text("For example X1-UA6") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { open() }),
            )
            OutlinedButton(onClick = ::open) { Text("Open system") }
        }
        val pages = (page.meta.total + page.meta.limit - 1) / page.meta.limit
        Note("Page ${page.meta.page} of $pages, ${formatNumber(page.meta.total.toLong())} systems")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            if (page.meta.page > 1) {
                OutlinedButton(onClick = { onShowPage(page.meta.page - 1) }) { Text("Previous page") }
            }
            if (page.meta.page < pages) {
                OutlinedButton(onClick = { onShowPage(page.meta.page + 1) }) { Text("Next page") }
            }
        }
    }
}
