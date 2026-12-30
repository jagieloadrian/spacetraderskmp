package com.anjo.spacetraders.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.painterResource
import spacetradersui.composeapp.generated.resources.Res
import spacetradersui.composeapp.generated.resources.ic_back
import spacetradersui.composeapp.generated.resources.ic_refresh

private val CONTENT_WIDTH = 1240.dp
private val WIDE_CONTENT = 800.dp
private val TILE_WIDTH = 380.dp
private val ROW_HEIGHT = 48.dp
private const val LARGE_TEXT = 1.5f
private val BAR_HEIGHT = 8.dp
private val STATUS_DOT = 10.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    title: String,
    busy: Boolean,
    messages: Flow<String>,
    onRefresh: () -> Unit,
    onBack: (() -> Unit)? = null,
    hint: String? = null,
    content: @Composable () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(messages) { messages.collect { snackbar.showSnackbar(it) } }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium) },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) { Icon(painterResource(Res.drawable.ic_back), tr("Back")) }
                        }
                    },
                    actions = {
                        LanguageMenu()
                        IconButton(onClick = onRefresh) { Icon(painterResource(Res.drawable.ic_refresh), tr("Refresh")) }
                    },
                )
                RainbowStripe()
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Column {
                if (hint != null) {
                    Box(Modifier.padding(start = Spacing.medium, top = Spacing.small, end = Spacing.medium)) { Note(hint) }
                }
                Box(Modifier.weight(1f)) { content() }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        }
    }
}

@Composable
fun LanguageMenu() {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) { Text(language.label) }
        DropdownMenu(open, { open = false }) {
            Language.entries.forEach {
                DropdownMenuItem(
                    { Text(it.label) },
                    onClick = {
                        open = false
                        chooseLanguage(it)
                    },
                )
            }
        }
    }
}

@Composable
fun ScreenColumn(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Layout(content, Modifier.widthIn(max = CONTENT_WIDTH).fillMaxWidth().padding(Spacing.medium)) { measurables, constraints ->
            val gap = Spacing.medium.roundToPx()
            val columns = if (constraints.maxWidth >= WIDE_CONTENT.roundToPx()) 2 else 1
            val width = (constraints.maxWidth - gap * (columns - 1)) / columns
            val heights = IntArray(columns)
            val placed =
                measurables.map { measurable ->
                    val section = measurable.measure(Constraints.fixedWidth(width))
                    val column = heights.indices.minBy { heights[it] }
                    val position = IntOffset(column * (width + gap), heights[column])
                    if (section.height > 0) heights[column] += section.height + gap
                    section to position
                }
            layout(constraints.maxWidth, (heights.max() - gap).coerceAtLeast(0)) {
                placed.forEach { (section, position) -> section.placeRelative(position) }
            }
        }
    }
}

@Composable
fun <T> ScreenList(
    items: List<T>,
    key: (T) -> Any,
    header: (@Composable () -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (header != null && maxWidth >= WIDE_CONTENT) {
            Row(Modifier.widthIn(max = CONTENT_WIDTH)) {
                Box(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Spacing.medium)) { header() }
                Tiles(items, key, null, Modifier.weight(1f), content)
            }
        } else {
            Tiles(items, key, header, Modifier.widthIn(max = CONTENT_WIDTH), content)
        }
    }
}

@Composable
private fun <T> Tiles(
    items: List<T>,
    key: (T) -> Any,
    header: (@Composable () -> Unit)?,
    modifier: Modifier,
    content: @Composable (T) -> Unit,
) {
    LazyVerticalStaggeredGrid(
        StaggeredGridCells.Adaptive(TILE_WIDTH),
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.medium),
        verticalItemSpacing = Spacing.small,
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        header?.let { item(span = StaggeredGridItemSpan.FullLine) { it() } }
        items(items, key) { content(it) }
    }
}

@Composable
fun Section(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Fact(
    label: String,
    value: String,
) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun Meter(
    label: String,
    value: Int,
    max: Int,
    color: Color,
) {
    if (max <= 0) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Fact(label, tr("{0} of {1}", value, max))
        ProgressBar(value.toFloat() / max, color)
    }
}

@Composable
fun ProgressBar(
    progress: Float,
    color: Color,
) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(BAR_HEIGHT),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeCap = StrokeCap.Butt,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
fun StatusDot(color: Color) {
    Box(Modifier.size(STATUS_DOT).background(color, CircleShape))
}

@Composable
fun StatusTag(
    text: String,
    color: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
        StatusDot(color)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun ItemRow(
    title: String,
    supporting: String,
    onClick: (() -> Unit)? = null,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
) {
    val stacked = LocalDensity.current.fontScale >= LARGE_TEXT
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (supporting.isNotBlank()) Note(supporting)
            }
            if (!stacked) trailing()
        }
        if (stacked) ActionRow(trailing)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionRow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) { content() }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

@Composable
fun UnitsDialog(
    title: String,
    max: Int,
    confirmLabel: String,
    onConfirm: (Int) -> Unit,
    hint: String = "",
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(max.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(tr("Units")) },
                isError = error != null,
                supportingText = { Text(error ?: tr("From 1 to {0}{1}", max, hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val units = text.trim().toIntOrNull()?.takeIf { it in 1..max }
                    if (units == null) {
                        error = tr("Enter a number from 1 to {0}", max)
                    } else {
                        onDismiss()
                        onConfirm(units)
                    }
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

data class Choice(
    val symbol: String,
    val title: String,
    val supporting: String = "",
)

@Composable
fun ChoiceDialog(
    title: String,
    choices: List<Choice>,
    emptyText: String,
    onChoose: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val visible = choices.filter { filter.isBlank() || it.matches(filter.trim()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                if (choices.size > FILTER_THRESHOLD) {
                    OutlinedTextField(filter, { filter = it }, label = { Text(tr("Filter")) }, singleLine = true)
                }
                if (visible.isEmpty()) Text(emptyText)
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(visible, { it.symbol }) { choice ->
                        ItemRow(
                            choice.title,
                            choice.supporting,
                            onClick = {
                                onDismiss()
                                onChoose(choice.symbol)
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

private const val FILTER_THRESHOLD = 8

private fun Choice.matches(filter: String) = title.contains(filter, ignoreCase = true) || supporting.contains(filter, ignoreCase = true)

@Composable
fun SymbolDialog(
    title: String,
    label: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var symbol by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = symbol,
                onValueChange = { symbol = it },
                label = { Text(label) },
                isError = error,
                supportingText = { Text(tr("For example X1-UA6-AB1C")) },
                singleLine = true,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    error = symbol.count { it == '-' } != 2
                    if (!error) {
                        onDismiss()
                        onConfirm(symbol.trim().uppercase())
                    }
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}
