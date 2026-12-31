package com.anjo.spacetraders.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.TradingPlace
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.StatusDot
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatRemaining
import com.anjo.spacetraders.ui.nameOf
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.readableInline
import com.anjo.spacetraders.ui.rememberCounted
import com.anjo.spacetraders.ui.rememberRemaining
import com.anjo.spacetraders.ui.tr
import com.anjo.spacetraders.ui.trGame
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import spacetradersui.composeapp.generated.resources.Res
import spacetradersui.composeapp.generated.resources.ic_bots
import spacetradersui.composeapp.generated.resources.ic_fleet
import kotlin.time.Clock

const val CONTRACT_TASK = "CONTRACTS"
private const val REFINING_BATCH = 100
private const val FLYING_STEP = 3
private const val LISTED_SHIPS = 6
private val PANEL_WIDTH = 304.dp
private val STEP_HEIGHT = 6.dp
private val STEP_COLORS = listOf(Accent.red, Accent.orange, Accent.yellow, Accent.green, Accent.blue)

interface CommandNavigation {
    fun openShip(symbol: String)

    fun openPlace(symbol: String)

    fun openShipyards()

    fun openAsteroids()

    fun openFleet()

    fun openHome()
}

@Composable
fun CommandPanel(
    command: Command,
    actions: CommandViewModel,
    navigation: CommandNavigation,
    clock: Clock = Clock.System,
) {
    Box(Modifier.width(PANEL_WIDTH).fillMaxHeight()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Column(Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small)) {
                Note(command.agent.symbol)
                Text(
                    credits(rememberCounted(command.agent.credits)),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                EarnedNote(command.earned)
            }
            NextStepSection(command, actions, navigation, clock)
            FleetSection(command, navigation, clock)
            GoodsSection(command, navigation)
        }
    }
}

@Composable
fun EarnedNote(earned: Long) {
    when {
        earned > 0 -> Note(tr("Earned since you opened the game: {0}", credits(earned)))
        earned < 0 -> Note(tr("Spent since you opened the game: {0}", credits(-earned)))
    }
}

@Composable
fun NextStepSection(
    command: Command,
    actions: CommandViewModel,
    navigation: CommandNavigation,
    clock: Clock = Clock.System,
) {
    val step = command.step
    Section(tr("Next step"), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        val number = step.number ?: FLYING_STEP.takeIf { step is NextStep.Wait && command.dashboard.contract != null }
        number?.let { StepProgress(it) }
        when (step) {
            is NextStep.Accept -> {
                Text(tr("Accept the contract. You get {0} at once.", credits(step.contract.terms.payment.onAccepted)))
                Button(onClick = { actions.accept(step.contract) }) { Text(tr("Accept contract")) }
            }

            is NextStep.WatchBot -> {
                Text(tr("{0} fulfils the contract by itself.", step.bot.shipSymbol))
                Note(trGame(step.bot.status))
                OutlinedButton(onClick = { navigation.openShip(step.bot.shipSymbol) }) { Text(tr("Open the ship")) }
            }

            is NextStep.HandOver -> {
                Text(tr("Every ship with a cargo hold has another task. {0} can take over the contract.", step.ship.symbol))
                Button(onClick = { actions.startBot(step.ship.symbol, CONTRACT_TASK) }) {
                    Text(tr("Give the contract to {0}", step.ship.symbol))
                }
            }

            is NextStep.Wait -> {
                Text(tr("{0} is on its way.", step.ship.symbol))
                Note(navigationLabel(step.ship.nav, clock))
                Note(tr("The next step appears when {0} arrives.", step.ship.symbol))
            }

            is NextStep.Search -> {
                Text(tr("Looking for a place that sells {0}.", readableInline(step.delivery.tradeSymbol)))
            }

            is NextStep.NoSeller -> {
                Text(tr("No market in this system sells {0}.", good(step.delivery.tradeSymbol)))
                Note(tr("Extract it from an asteroid with a mining laser. A bot can do it for you."))
                BotOffer(step.ship, actions, isMain = true)
                OutlinedButton(onClick = navigation::openAsteroids) { Text(tr("Show asteroids")) }
            }

            is NextStep.Extract -> {
                Text(tr("{0} is at an asteroid. Extract {1} there.", step.ship.symbol, good(step.delivery.tradeSymbol)))
                Button(onClick = { navigation.openShip(step.ship.symbol) }) { Text(tr("Open the ship")) }
                BotOffer(step.ship, actions)
            }

            is NextStep.EmptyHold -> {
                Text(tr("The hold of {0} is full of other goods. Sell them or drop them.", step.ship.symbol))
                Button(onClick = { navigation.openShip(step.ship.symbol) }) { Text(tr("Open the ship")) }
            }

            is NextStep.FlyToSeller -> {
                Text(tr("Buy {0} at {1}.", good(step.delivery.tradeSymbol), step.seller.waypointSymbol))
                SendButton(step.ship, step.seller.waypointSymbol, step.seller, actions, navigation)
                BotOffer(step.ship, actions)
            }

            is NextStep.Buy -> {
                Text(
                    tr(
                        "{0} is where {1} is sold. Buy {2} units.",
                        step.ship.symbol,
                        good(step.delivery.tradeSymbol),
                        minOf(step.delivery.unitsLeft, step.ship.cargo.capacity) - step.ship.cargo.unitsOf(step.delivery.tradeSymbol),
                    ),
                )
                Button(onClick = { navigation.openPlace(step.ship.nav.waypointSymbol) }) { Text(tr("Open the market")) }
                BotOffer(step.ship, actions)
            }

            is NextStep.FlyToCustomer -> {
                Text(tr("The cargo is ready. Take it to {0}.", step.delivery.destinationSymbol))
                SendButton(step.ship, step.delivery.destinationSymbol, step.customer, actions, navigation)
                BotOffer(step.ship, actions)
            }

            is NextStep.Deliver -> {
                Text(tr("{0} is at the customer with the cargo.", step.ship.symbol))
                Button(onClick = { actions.deliver(step) }) { Text(tr("Deliver the cargo")) }
            }

            is NextStep.Collect -> {
                Text(tr("Everything is delivered. You get {0}.", credits(step.contract.terms.payment.onFulfilled)))
                Button(onClick = { actions.collect(step.contract) }) { Text(tr("Collect payment")) }
            }

            is NextStep.FlyToHeadquarters -> {
                Text(tr("You have no contract. Fly to the headquarters to get one."))
                SendButton(step.ship, step.headquarters, step.place, actions, navigation)
                BotOffer(step.ship, actions)
            }

            is NextStep.AskForContract -> {
                Text(tr("{0} is at the headquarters. Ask for a new contract.", step.ship.symbol))
                Button(onClick = { actions.askForContract(step.ship) }) { Text(tr("Ask for a contract")) }
            }

            is NextStep.StartBot -> {
                var choosing by remember { mutableStateOf(false) }
                Text(tr("{0} waits for orders. A bot can earn credits with it.", step.ship.symbol))
                Button(onClick = { choosing = true }) { Text(tr("Choose a bot for {0}", step.ship.symbol)) }
                if (choosing) BotDialog(step.ship, { actions.startBot(step.ship.symbol, it) }) { choosing = false }
            }

            is NextStep.BuyShip -> {
                Text(tr("All ships are working. Buy another one to earn faster."))
                Button(onClick = navigation::openShipyards) { Text(tr("Show shipyards")) }
            }
        }
        command.dashboard.contract?.let { ContractProgress(it, clock) }
    }
}

private fun good(symbol: String) = readableInline(symbol)

@Composable
private fun StepProgress(current: Int) {
    val names = listOf(tr("Accept"), tr("Get the goods"), tr("Fly"), tr("Deliver"), tr("Collect"))
    val label = tr("Step {0} of {1}: {2}", current, CONTRACT_STEPS, names[current - 1])
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            STEP_COLORS.forEachIndexed { index, color ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(STEP_HEIGHT)
                        .background(if (index < current) color else MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Note(label)
    }
}

@Composable
private fun ContractProgress(
    contract: Contract,
    clock: Clock,
) {
    contract.terms.deliver.forEach { Meter(readable(it.tradeSymbol), it.unitsFulfilled, it.unitsRequired, Accent.green) }
    Note(tr("Time left: {0}", formatRemaining(rememberRemaining(contract.terms.deadline, clock))))
}

@Composable
private fun SendButton(
    ship: Ship,
    waypoint: String,
    place: TradingPlace?,
    actions: CommandViewModel,
    navigation: CommandNavigation,
) {
    val fuel = place?.let { fuelNeeded(ship, ship.distanceTo(it.x, it.y)) } ?: 0
    if (fuel > ship.fuel.current) {
        Note(tr("Not enough fuel: needs {0}, has {1}. Refuel or choose the drift mode.", fuel, ship.fuel.current))
        Button(onClick = { navigation.openShip(ship.symbol) }) { Text(tr("Open the ship")) }
    } else {
        Button(onClick = { actions.send(ship, waypoint) }) { Text(tr("Send {0}", ship.symbol)) }
        if (fuel > 0) Note(tr("Uses {0} of {1} fuel", fuel, ship.fuel.current))
    }
}

@Composable
private fun BotOffer(
    ship: Ship,
    actions: CommandViewModel,
    isMain: Boolean = false,
) {
    val start = { actions.startBot(ship.symbol, CONTRACT_TASK) }
    if (isMain) {
        Button(onClick = start) { Text(tr("Let a bot do it")) }
    } else {
        OutlinedButton(onClick = start) { Text(tr("Let a bot do it")) }
    }
}

@Composable
fun BotDialog(
    ship: Ship,
    onChoose: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceDialog(
        tr("Choose a task for {0}", ship.symbol),
        botTasks(ship),
        tr("No task matches the filter"),
        onChoose,
        onDismiss,
    )
}

fun botTasks(ship: Ship): List<Choice> {
    val hasHold = ship.cargo.capacity > 0
    val hasRefinery = ship.modules.any { "REFINERY" in it.symbol } && ship.cargo.capacity >= REFINING_BATCH
    val hasSiphon = hasHold && ship.mounts.any { it.symbol.startsWith("MOUNT_GAS_SIPHON") }
    return listOfNotNull(
        Choice(CONTRACT_TASK, tr("Contracts"), tr("Accepts contracts, buys or mines the goods and delivers them.")).takeIf { hasHold },
        Choice("MINING", tr("Mining"), tr("Extracts ore, delivers it to a contract or sells it.")).takeIf { hasHold && ship.canExtract },
        Choice("SIPHONING", tr("Siphoning"), tr("Collects gas at a gas giant and sells it.")).takeIf { hasSiphon },
        Choice(
            "REFINING",
            tr("Refining"),
            tr("Takes ore from your mining ships and makes 10 units of metal from 100. Ore alone usually sells for more."),
        ).takeIf { hasRefinery },
        Choice(
            "TRADING",
            tr("Trading"),
            if (hasHold) {
                tr(
                    "Buys goods where they are cheap and sells them for more.",
                )
            } else {
                tr("Records the prices of all markets in this system.")
            },
        ),
        Choice(
            "JUMP_TRADING",
            tr("Trading between systems"),
            tr("Trades through jump gates and describes new places. A jump costs about 11 000 credits and needs an open gate."),
        ).takeIf { hasHold },
    )
}

@Composable
fun FleetSection(
    command: Command,
    navigation: CommandNavigation,
    clock: Clock = Clock.System,
) {
    val hidden = command.fleet.size - LISTED_SHIPS
    Section(tr("Fleet")) {
        command.fleet.take(LISTED_SHIPS).forEach { duty ->
            ItemRow(
                duty.ship.symbol,
                dutyLabel(duty, clock),
                onClick = { navigation.openShip(duty.ship.symbol) },
                leading = { StatusDot(duty.color) },
            )
        }
        if (hidden > 0) OutlinedButton(onClick = navigation::openFleet) { Text(tr("Show {0} more ships", hidden)) }
    }
}

val ShipDuty.color
    get() =
        when {
            bot?.active == false -> Accent.red
            bot != null -> Accent.green
            ship.nav.isInTransit -> Accent.magenta
            else -> Accent.orange
        }

@Composable
fun dutyLabel(
    duty: ShipDuty,
    clock: Clock,
): String {
    val bot = duty.bot
    return when {
        bot?.active == false -> tr("Bot stopped. {0}", trGame(bot.status))
        bot != null -> tr("{0} bot. {1}", readable(bot.task), trGame(bot.status))
        duty.ship.nav.isInTransit -> navigationLabel(duty.ship.nav, clock)
        else -> tr("Waits for orders at {0}", duty.ship.nav.waypointSymbol)
    }
}

@Composable
fun GoodsSection(
    command: Command,
    navigation: CommandNavigation,
) {
    val ships = command.dashboard.ships
    Section(tr("Goods on board")) {
        Meter(tr("All holds"), ships.sumOf { it.cargo.units }, ships.sumOf { it.cargo.capacity }, Accent.blue)
        if (command.goods.isEmpty()) Note(tr("The holds are empty."))
        command.goods.forEach { cargo ->
            val buyer = cargo.buyer?.waypointSymbol
            ItemRow(
                nameOf(cargo.item.symbol, cargo.item.name),
                when {
                    cargo.isOrdered -> tr("Keep it for the contract")
                    buyer != null -> tr("Sell at {0}", buyer)
                    command.places == null -> tr("Looking for a buyer")
                    else -> tr("No market here buys it")
                },
                onClick = if (cargo.isOrdered || buyer == null) null else ({ navigation.openPlace(buyer) }),
            ) { Text(cargo.item.units.toString()) }
        }
    }
}

@Composable
fun CommandStrip(
    command: Command,
    onOpen: () -> Unit,
) {
    Surface(onClick = onOpen, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = Spacing.medium, vertical = Spacing.small),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(credits(rememberCounted(command.agent.credits)), Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
            Count(Res.drawable.ic_fleet, command.fleet.size, tr("Your ships: {0}", command.fleet.size))
            Count(Res.drawable.ic_bots, command.workingBots, tr("Working bots: {0}", command.workingBots))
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
