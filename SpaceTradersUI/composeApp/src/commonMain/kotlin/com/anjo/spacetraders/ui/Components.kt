package com.anjo.spacetraders.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.painterResource
import spacetradersui.composeapp.generated.resources.Res
import spacetradersui.composeapp.generated.resources.ic_back
import spacetradersui.composeapp.generated.resources.ic_check
import spacetradersui.composeapp.generated.resources.ic_next
import spacetradersui.composeapp.generated.resources.ic_refresh

private val CONTENT_WIDTH = 1240.dp
private val WIDE_CONTENT = 800.dp
private val TILE_WIDTH = 380.dp
private val ROW_HEIGHT = 48.dp
private const val LARGE_TEXT = 1.5f
private val BAR_HEIGHT = 8.dp
private val BAR_CELL = 12.dp
private const val BAR_MILLIS = 300
const val BAR_ALPHA = 0.55f
private val STATUS_DOT = 10.dp
private val SMALLEST_TITLE = 14.sp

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
    LaunchedEffect(messages) { messages.collectLatest { snackbar.showSnackbar(it) } }
    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            Column {
                TopAppBar(
                    title = { ScreenTitle(title) },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) { Icon(painterResource(Res.drawable.ic_back), tr("Back")) }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = BAR_ALPHA)),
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
private fun ScreenTitle(title: String) {
    val style = MaterialTheme.typography.headlineMedium
    Text(
        title,
        Modifier.semantics { heading() },
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(SMALLEST_TITLE, style.fontSize),
    )
}

@Composable
fun ChoiceChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon =
            if (isSelected) {
                { Icon(painterResource(Res.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
            } else {
                null
            },
    )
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
            HorizontalDivider()
            DropdownMenuItem(
                { Text(tr("Animations")) },
                onClick = { chooseEffects(!effectsOn) },
                modifier =
                    Modifier.semantics {
                        role = Role.Switch
                        toggleableState = ToggleableState(effectsOn)
                    },
                trailingIcon = { Switch(effectsOn, onCheckedChange = null) },
            )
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Adaptive(TILE_WIDTH),
            Modifier.widthIn(max = CONTENT_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.medium),
            verticalItemSpacing = Spacing.medium,
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            header?.let { item(span = StaggeredGridItemSpan.FullLine) { it() } }
            items(items, key) { content(it) }
        }
    }
}

@Composable
fun Section(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .reveal()
            .panel(color)
            .padding(Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        content()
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
    val target = progress.coerceIn(0f, 1f)
    val shown by animateFloatAsState(target, motion(BAR_MILLIS))
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        Modifier.fillMaxWidth().height(BAR_HEIGHT).progressSemantics(target).drawBehind {
            val step = size.width / (size.width / BAR_CELL.toPx()).toInt().coerceAtLeast(1)
            val cell = Size(step - 2.dp.toPx(), size.height)

            fun cells(color: Color) {
                var left = 0f
                while (left < size.width - 1f) {
                    drawRect(color, Offset(left, 0f), cell)
                    left += step
                }
            }
            cells(track)
            clipRect(right = size.width * shown) { cells(color) }
        },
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
            if (onClick != null) Icon(painterResource(Res.drawable.ic_next), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (stacked) ActionRow(trailing)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) { content() }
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

    fun submit() {
        val units = text.trim().toIntOrNull()?.takeIf { it in 1..max }
        if (units == null) {
            error = tr("Enter a number from 1 to {0}", max)
        } else {
            onDismiss()
            onConfirm(units)
        }
    }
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        },
        confirmButton = {
            Button(onClick = ::submit) { Text(confirmLabel) }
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

    fun submit() {
        error = symbol.count { it == '-' } != 2
        if (!error) {
            onDismiss()
            onConfirm(symbol.trim().uppercase())
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = symbol,
                onValueChange = { symbol = it },
                label = { Text(label) },
                isError = error,
                supportingText = {
                    Text(if (error) tr("Use three parts with hyphens, for example X1-UA6-AB1C") else tr("For example X1-UA6-AB1C"))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        },
        confirmButton = {
            Button(onClick = ::submit) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}
