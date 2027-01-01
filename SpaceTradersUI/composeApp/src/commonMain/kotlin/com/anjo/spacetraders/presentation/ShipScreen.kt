package com.anjo.spacetraders.presentation

import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.CargoItem
import com.anjo.spacetraders.api.FlightMode
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.Survey
import com.anjo.spacetraders.ui.ARRIVAL_CHECK
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.ActionRow
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceChip
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.ConfirmDialog
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenColumn
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.ShipStage
import com.anjo.spacetraders.ui.StatusTag
import com.anjo.spacetraders.ui.SymbolDialog
import com.anjo.spacetraders.ui.UnitsDialog
import com.anjo.spacetraders.ui.WaypointKind
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.nameOf
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.rememberRemaining
import com.anjo.spacetraders.ui.tr
import com.anjo.spacetraders.ui.trGame
import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val PERCENT = 100
private const val LOW_CONDITION = 50
private val BOT_CHECK = 15.seconds
private val REFINED_GOODS =
    listOf("IRON", "COPPER", "SILVER", "GOLD", "ALUMINUM", "PLATINUM", "URANITE", "MERITIUM", "FUEL")

@Composable
fun ShipContent(
    state: Loadable<ShipState>,
    actions: ShipViewModel,
    onOpenWaypoint: (String) -> Unit,
    onOpenMap: () -> Unit,
    clock: Clock = Clock.System,
) {
    LoadableContent(state, actions::refresh) { (ship, surveys, bot, atShipyard) ->
        val arrival = ship.nav.route.arrival
        val isFlying = ship.nav.isInTransit
        if (isFlying || bot?.active == true) {
            LaunchedEffect(arrival, isFlying) {
                delay(if (isFlying) (arrival - clock.now()).coerceAtLeast(Duration.ZERO) + 1.seconds else BOT_CHECK)
                while (true) {
                    actions.poll().join()
                    delay(if (isFlying) ARRIVAL_CHECK else BOT_CHECK)
                }
            }
        }
        ScreenColumn {
            ShipStage(ship, clock)
            NavigationSection(ship, actions, onOpenWaypoint, onOpenMap, clock)
            CargoSection(ship, actions)
            BotSection(ship, bot, actions)
            if (!ship.nav.isInTransit) WorkSection(ship, surveys, actions, clock)
            EquipmentSection(ship, actions::remove)
            ServiceSection(ship, atShipyard, actions)
        }
    }
}

@Composable
private fun NavigationSection(
    ship: Ship,
    actions: ShipViewModel,
    onOpenWaypoint: (String) -> Unit,
    onOpenMap: () -> Unit,
    clock: Clock,
) {
    var warping by remember { mutableStateOf(false) }
    Section(readable(ship.registration.role)) {
        NavigationTag(ship.nav, clock)
        Meter(tr("Fuel"), ship.fuel.current, ship.fuel.capacity, Accent.orange)
        Text(tr("Flight mode"))
        ActionRow {
            FlightMode.all.forEach { mode ->
                ChoiceChip(readable(mode), mode == ship.nav.flightMode) { actions.setFlightMode(mode) }
            }
        }
        Note(flightModeHint(ship.nav.flightMode))
        ActionRow {
            if (!ship.nav.isInTransit) {
                ActionButton(tr("Choose a destination on the map"), isMain = !ship.isReadyToMine, onOpenMap)
                FilledTonalButton(onClick = actions::refuel) { Text(tr("Refuel")) }
                if (ship.nav.route.destination.type == ShipViewModel.JUMP_GATE) {
                    FilledTonalButton(onClick = actions::openJumps) { Text(tr("Jump to another system")) }
                }
                if (ship.modules.any { it.symbol.startsWith("MODULE_WARP_DRIVE") }) {
                    OutlinedButton(onClick = { warping = true }) { Text(tr("Warp to another system")) }
                }
                OutlinedButton(onClick = actions::negotiateContract) { Text(tr("Ask for a contract")) }
            }
            TextButton(onClick = { onOpenWaypoint(ship.nav.waypointSymbol) }) { Text(tr("Open this place")) }
        }
    }
    if (warping) {
        SymbolDialog(tr("Warp to another system"), tr("Waypoint"), tr("Start warp"), actions::warp) { warping = false }
    }
}

@Composable
private fun ActionButton(
    label: String,
    isMain: Boolean,
    onClick: () -> Unit,
) {
    if (isMain) Button(onClick) { Text(label) } else FilledTonalButton(onClick) { Text(label) }
}

@Composable
private fun CargoSection(
    ship: Ship,
    actions: ShipViewModel,
) {
    var dropping by remember { mutableStateOf<CargoItem?>(null) }
    Section(tr("Cargo")) {
        Meter(tr("Units in the hold"), ship.cargo.units, ship.cargo.capacity, Accent.blue)
        if (ship.cargo.inventory.isEmpty()) Note(tr("The hold is empty. Extract resources or buy goods at a market."))
        ship.cargo.inventory.forEach { item ->
            ItemRow(nameOf(item.symbol, item.name), tr("{0} units", item.units)) {
                if (item.symbol.startsWith("MOUNT_") || item.symbol.startsWith("MODULE_")) {
                    TextButton(onClick = { actions.install(item.symbol) }) { Text(tr("Install")) }
                }
                TextButton(onClick = { dropping = item }) { Text(tr("Drop")) }
            }
        }
    }
    dropping?.let { item ->
        UnitsDialog(tr("Drop {0}", nameOf(item.symbol, item.name)), item.units, tr("Drop cargo"), { actions.jettison(item.symbol, it) }) {
            dropping =
                null
        }
    }
}

@Composable
private fun WorkSection(
    ship: Ship,
    surveys: List<Survey>,
    actions: ShipViewModel,
    clock: Clock,
) {
    val canSurvey = ship.mounts.any { it.symbol.startsWith("MOUNT_SURVEYOR") }
    val canExtract = ship.canExtract
    val canSiphon = ship.mounts.any { it.symbol.startsWith("MOUNT_GAS_SIPHON") }
    val canRefine = ship.modules.any { "REFINERY" in it.symbol }
    if (!canSurvey && !canExtract && !canSiphon && !canRefine) return

    var refining by remember { mutableStateOf(false) }
    val place = WaypointKind.of(ship.nav.route.destination.type)
    val cooldown = ship.cooldown.expiration?.let { rememberRemaining(it, clock) } ?: Duration.ZERO
    Section(tr("Extraction")) {
        when {
            cooldown.isPositive() -> {
                Note(tr("Ready in {0}", formatRemaining(cooldown)))
            }

            else -> {
                ActionRow {
                    if (canExtract && place.isMined) ActionButton(tr("Extract"), isMain = ship.isReadyToMine) { actions.extract() }
                    if (canSurvey && place.isMined) FilledTonalButton(onClick = actions::survey) { Text(tr("Survey")) }
                    if (canSiphon &&
                        place == WaypointKind.GAS_GIANT
                    ) {
                        FilledTonalButton(onClick = actions::siphon) { Text(tr("Siphon gas")) }
                    }
                    if (canRefine) FilledTonalButton(onClick = { refining = true }) { Text(tr("Refine")) }
                }
            }
        }
        if ((canExtract || canSurvey) && !place.isMined) Note(tr("Ore can be extracted only at an asteroid. Fly to one first."))
        if (canSiphon && place != WaypointKind.GAS_GIANT) Note(tr("Gas can be siphoned only at a gas giant. Fly to one first."))
        surveys.forEach { survey ->
            val left = rememberRemaining(survey.expiration, clock)
            ItemRow(
                survey.deposits.joinToString { readable(it.symbol) },
                tr("{0} deposit, {1} left", readable(survey.size), formatRemaining(left)),
            ) {
                if (canExtract && !cooldown.isPositive() && left.isPositive()) {
                    TextButton(onClick = { actions.extract(survey) }) { Text(tr("Extract here")) }
                }
            }
        }
    }
    if (refining) {
        ChoiceDialog(
            tr("Choose a product"),
            REFINED_GOODS.map { Choice(it, readable(it)) },
            tr("No product matches the filter"),
            actions::refine,
        ) { refining = false }
    }
}

@Composable
private fun BotSection(
    ship: Ship,
    bot: Bot?,
    actions: ShipViewModel,
) {
    var choosing by remember { mutableStateOf(false) }
    Section(tr("Bot")) {
        if (bot?.active == true) {
            StatusTag(tr("{0} bot", readable(bot.task)), Accent.green)
            Note(trGame(bot.status))
            Note(tr("The bot decides where this ship flies and what it carries. Stop the bot to fly it on your own."))
            OutlinedButton(onClick = actions::stopBot) { Text(tr("Stop bot")) }
        } else {
            if (bot != null) StatusTag(tr("Bot stopped. {0}", trGame(bot.status)), Accent.red)
            Note(tr("You fly this ship. A bot can earn credits with it, also when this window is closed."))
            OutlinedButton(onClick = { choosing = true }) { Text(tr("Start bot")) }
        }
    }
    if (choosing) BotDialog(ship, actions::startBot) { choosing = false }
}

@Composable
private fun ServiceSection(
    ship: Ship,
    atShipyard: Boolean,
    actions: ShipViewModel,
) {
    Section(tr("Technical state")) {
        ConditionMeter(tr("Frame"), ship.frame.condition)
        ConditionMeter(tr("Reactor"), ship.reactor.condition)
        ConditionMeter(tr("Engine"), ship.engine.condition)
        if (atShipyard) {
            ActionRow {
                if (ship.isWorn) FilledTonalButton(onClick = actions::askForRepair) { Text(tr("Repair")) }
                OutlinedButton(onClick = actions::askForScrap) { Text(tr("Scrap the ship")) }
            }
            if (!ship.isWorn) Note(tr("The ship needs no repair."))
        } else {
            Note(tr("Fly to a shipyard to repair or scrap the ship."))
        }
    }
}

@Composable
private fun ConditionMeter(
    label: String,
    condition: Double,
) {
    val percent = (condition * PERCENT).toInt()
    Meter(label, percent, PERCENT, if (percent < LOW_CONDITION) Accent.red else Accent.green)
}

private val Ship.isWorn get() = listOf(frame, reactor, engine).any { it.condition < 1 }

@Composable
fun ServiceDialog(
    ship: String,
    offer: ServiceOffer,
    actions: ShipViewModel,
) {
    ConfirmDialog(
        if (offer.isScrap) tr("Scrap {0}?", ship) else tr("Repair {0}?", ship),
        if (offer.isScrap) {
            tr("You get {0}. The ship and its cargo are gone for good.", credits(offer.price))
        } else {
            tr("The repair costs {0}.", credits(offer.price))
        },
        if (offer.isScrap) tr("Scrap the ship") else tr("Repair"),
        if (offer.isScrap) actions::scrap else actions::repair,
        actions::closeOffer,
    )
}

@Composable
private fun EquipmentSection(
    ship: Ship,
    onRemove: (String) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val parts = ship.mounts + ship.modules
    Section(tr("Equipment")) {
        TextButton(onClick = { open = !open }) {
            Text(if (open) tr("Hide equipment") else tr("Show equipment: {0}", parts.size))
        }
        if (open) {
            parts.forEach { part ->
                ItemRow(nameOf(part.symbol, part.name), "") {
                    if (!ship.nav.isInTransit) TextButton(onClick = { onRemove(part.symbol) }) { Text(tr("Remove")) }
                }
            }
            Note(tr("The equipment can be changed only at a shipyard."))
        }
    }
}

@Composable
fun JumpDialog(
    connections: List<String>,
    onJump: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceDialog(
        tr("Jump to another system"),
        connections.map { Choice(it, it, tr("Jump gate connection")) },
        tr("No waypoint matches the filter"),
        onJump,
        onDismiss,
    )
}

private fun flightModeHint(mode: String) =
    when (mode) {
        FlightMode.DRIFT -> tr("Drift uses almost no fuel, but is very slow.")
        FlightMode.STEALTH -> tr("Stealth is slower than cruise and hides the ship.")
        FlightMode.BURN -> tr("Burn is the fastest and uses twice as much fuel.")
        else -> tr("Cruise is the normal speed and fuel use.")
    }
