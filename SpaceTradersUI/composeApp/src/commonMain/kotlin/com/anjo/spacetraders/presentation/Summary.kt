package com.anjo.spacetraders.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anjo.spacetraders.api.Agent
import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.CargoItem
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.nameOf
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import spacetradersui.composeapp.generated.resources.Res
import spacetradersui.composeapp.generated.resources.ic_bots
import spacetradersui.composeapp.generated.resources.ic_fleet
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

private const val NOT_FOUND = 404
private val REFRESH_INTERVAL = 15.seconds
private val PANEL_WIDTH = 232.dp
private val ROW_HEIGHT = 48.dp

data class Summary(
    val agent: Agent,
    val dashboard: Dashboard,
) {
    val ships = dashboard.ships.size
    val workingBots = dashboard.bots.count { it.active }
    val flying = dashboard.ships.count { it.nav.isInTransit }
    val cargoUnits = dashboard.ships.sumOf { it.cargo.units }
    val cargoCapacity = dashboard.ships.sumOf { it.cargo.capacity }
    val goods =
        dashboard.ships
            .flatMap { it.cargo.inventory }
            .groupBy { it.symbol }
            .map { (symbol, items) -> CargoItem(symbol, items.first().name, items.sumOf { it.units }) }
            .sortedByDescending { it.units }
}

class SummaryViewModel(
    private val api: GameApi,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val mutableSummary = MutableStateFlow<Summary?>(null)

    val summary: StateFlow<Summary?> = mutableSummary.asStateFlow()

    init {
        viewModelScope.launch {
            api.changes.collectLatest {
                while (true) {
                    refresh()
                    delay(REFRESH_INTERVAL)
                }
            }
        }
    }

    private suspend fun refresh() {
        try {
            mutableSummary.value = Summary(api.myAgent(), api.dashboard(clock))
        } catch (e: ApiException) {
            if (e.status == NOT_FOUND) mutableSummary.value = null
        }
    }
}

@Composable
fun SummaryPanel(
    summary: Summary,
    onOpenFleet: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenContracts: () -> Unit,
    clock: Clock = Clock.System,
) {
    Surface(Modifier.width(PANEL_WIDTH).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Column {
                Note(summary.agent.symbol)
                Text(credits(summary.agent.credits), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            Block(onOpenFleet) {
                Fact(tr("Ships"), summary.ships.toString())
                Fact(tr("In flight"), summary.flying.toString())
            }
            Block(onOpenBots) { Fact(tr("Working bots"), summary.workingBots.toString()) }
            Block(onOpenContracts) {
                val contract = summary.dashboard.contract
                if (contract == null) Fact(tr("Contract"), tr("None")) else Note(tr("Contract"))
                contract?.terms?.deliver?.forEach { Meter(readable(it.tradeSymbol), it.unitsFulfilled, it.unitsRequired, Accent.green) }
                contract?.let { Note(tr("Time left: {0}", formatRemaining(rememberRemaining(it.terms.deadline, clock)))) }
            }
            Block(onOpenFleet) {
                Meter(tr("Cargo of all ships"), summary.cargoUnits, summary.cargoCapacity, Accent.blue)
                if (summary.goods.isEmpty()) Note(tr("The holds are empty."))
                summary.goods.forEach { Fact(nameOf(it.symbol, it.name), it.units.toString()) }
            }
        }
    }
}

@Composable
private fun Block(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(Spacing.tiny, Alignment.CenterVertically),
    ) { content() }
}

@Composable
fun SummaryStrip(summary: Summary) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(credits(summary.agent.credits), Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
            Count(Res.drawable.ic_fleet, summary.ships, tr("Your ships: {0}", summary.ships))
            Count(Res.drawable.ic_bots, summary.workingBots, tr("Working bots: {0}", summary.workingBots))
        }
    }
}

@Composable
private fun Count(
    icon: DrawableResource,
    count: Int,
    description: String,
) {
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(Spacing.tiny),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(Spacing.medium))
        Text(count.toString())
    }
}
