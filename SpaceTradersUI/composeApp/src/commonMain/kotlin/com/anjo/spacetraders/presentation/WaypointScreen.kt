package com.anjo.spacetraders.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anjo.spacetraders.api.CargoRequest
import com.anjo.spacetraders.api.Construction
import com.anjo.spacetraders.api.Market
import com.anjo.spacetraders.api.PricedGood
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipCargoRequest
import com.anjo.spacetraders.api.ShipOffer
import com.anjo.spacetraders.api.Shipyard
import com.anjo.spacetraders.api.TradeGood
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.ConfirmDialog
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.Hologram
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.PlaceStage
import com.anjo.spacetraders.ui.ScreenColumn
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.Spacecraft
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.StatusDot
import com.anjo.spacetraders.ui.UnitsDialog
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatNumber
import com.anjo.spacetraders.ui.nameOf
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.readableInline
import com.anjo.spacetraders.ui.tr
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private val PRICE_WIDTH = 104.dp

private const val FUEL = "FUEL"
private val SHIPS_REFRESH = 10.seconds

private data class Trade(
    val good: PricedGood,
    val ship: Ship,
    val buying: Boolean,
) {
    val units =
        if (buying) {
            minOf(ship.cargo.capacity - ship.cargo.units, good.tradeVolume)
        } else {
            minOf(ship.cargo.unitsOf(good.symbol), good.tradeVolume)
        }
}

@Composable
fun WaypointContent(
    state: Loadable<WaypointState>,
    actions: WaypointViewModel,
    onOpenSystem: (String) -> Unit,
    onOpenWaypoint: (String) -> Unit,
    onOpenShip: (String) -> Unit,
    onSendShip: () -> Unit,
    ordered: Set<String> = emptySet(),
) {
    LaunchedEffect(actions) {
        while (true) {
            delay(SHIPS_REFRESH)
            actions.refreshShips()
        }
    }
    LoadableContent(state, actions::refresh) { current ->
        ScreenColumn {
            PlaceStage(current.waypoint, current.ships)
            Section(tr("About this place")) {
                Fact(tr("Position"), "${current.waypoint.x}, ${current.waypoint.y}")
                Fact(
                    tr("Traits"),
                    current.waypoint.traits
                        .joinToString { nameOf(it.symbol, it.name) }
                        .ifEmpty { tr("None known") },
                )
                OutlinedButton(onClick = { onOpenSystem(current.waypoint.systemSymbol) }) {
                    Text(tr("Open system {0}", current.waypoint.systemSymbol))
                }
            }
            Section(tr("Your ships here")) {
                if (current.ships.isEmpty()) Note(tr("None of your ships is here. You need one to trade, buy ships or work."))
                current.ships.forEach { ship ->
                    ItemRow(
                        ship.symbol,
                        if (ship.symbol in current.automated) tr("Flown by a bot") else "",
                        onClick = { onOpenShip(ship.symbol) },
                        leading = { StatusDot(ship.nav.color) },
                    )
                }
                if (current.ships.isEmpty()) Button(onClick = onSendShip) { Text(tr("Send a ship here")) }
            }
            current.shipyard?.let { ShipyardSection(it, actions::buyShip) }
            current.market?.let { MarketSection(it, current.ships, current.automated, current.supplyChain, ordered, actions) }
            current.construction?.let { ConstructionSection(it, current.ships, actions::supply) }
            current.jumpGate?.let { gate ->
                Section(tr("Jump gate")) {
                    Note(tr("A ship that is here can jump to these places. Open its screen to jump."))
                    gate.connections.forEach { ItemRow(it, "", onClick = { onOpenWaypoint(it) }) }
                }
            }
        }
    }
}

@Composable
private fun ShipyardSection(
    shipyard: Shipyard,
    onBuy: (String) -> Unit,
) {
    var buying by remember { mutableStateOf<ShipOffer?>(null) }
    Section(tr("Shipyard")) {
        if (shipyard.ships.isEmpty()) {
            Note(tr("Prices are visible only when one of your ships is here."))
            shipyard.shipTypes.forEach { ItemRow(readable(it.type), shipPurpose(it.type).orEmpty()) }
        }
        shipyard.ships.forEach { offer ->
            ItemRow(
                nameOf(offer.type, offer.name),
                "${credits(offer.purchasePrice)}. ${shipPurpose(offer.type) ?: offer.description}",
                leading = { Hologram(Spacecraft.of(offer.type), Accent.blue, nameOf(offer.type, offer.name)) },
            ) {
                FilledTonalButton(onClick = { buying = offer }) { Text(tr("Buy ship")) }
            }
        }
    }
    buying?.let { offer ->
        ConfirmDialog(
            tr("Buy {0}?", nameOf(offer.type, offer.name)),
            tr("The ship costs {0}. Selling it back returns only a part of the price.", credits(offer.purchasePrice)),
            tr("Buy ship"),
            { onBuy(offer.type) },
        ) { buying = null }
    }
}

@Composable
private fun MarketSection(
    market: Market,
    ships: List<Ship>,
    automated: Set<String>,
    supplyChain: Map<String, List<String>>,
    ordered: Set<String>,
    actions: WaypointViewModel,
) {
    var selected by remember { mutableStateOf<String?>(null) }
    var choosingShip by remember { mutableStateOf(false) }
    var trade by remember { mutableStateOf<Trade?>(null) }
    val ship = ships.firstOrNull { it.symbol == selected } ?: ships.minByOrNull { it.symbol in automated }
    Section(tr("Market")) {
        if (market.tradeGoods.isEmpty()) {
            Note(tr("Prices are visible only when one of your ships is here."))
        } else if (ship == null) {
            Note(tr("Send a ship here to trade."))
        } else {
            Meter(tr("Cargo of {0}", ship.symbol), ship.cargo.units, ship.cargo.capacity, Accent.blue)
            if (ship.symbol in automated) {
                Note(tr("A bot flies {0} and can change its cargo at any moment. Stop the bot to trade on your own.", ship.symbol))
            }
            if (ship.fuel.capacity > 0 && market.tradeGoods.any { it.symbol == FUEL }) {
                Meter(tr("Fuel in the tank"), ship.fuel.current, ship.fuel.capacity, Accent.orange)
                FilledTonalButton(onClick = { actions.refuel(ship.symbol) }, enabled = ship.fuel.current < ship.fuel.capacity) {
                    Text(tr("Fill the tank of {0}", ship.symbol))
                }
            }
            if (ships.size > 1) OutlinedButton(onClick = { choosingShip = true }) { Text(tr("Change ship")) }
        }
        if (ship != null && market.tradeGoods.isNotEmpty() && ship.cargo.units >= ship.cargo.capacity) {
            Note(tr("The hold of {0} is full, so it can only sell.", ship.symbol))
        }
        market.tradeGoods.sortedByDescending { it.symbol in ordered }.forEach { good ->
            val terms = tr("{0}, supply {1}", readable(good.type), readableInline(good.supply))
            ItemRow(
                readable(good.symbol),
                if (good.symbol in ordered) tr("Needed for the contract. {0}", terms) else terms,
                leading = { StatusDot(supplyColor(good.supply)) },
            ) {
                PriceButton(tr("Buy"), good.purchasePrice, ship?.let { Trade(good, it, buying = true) }) { trade = it }
                PriceButton(tr("Sell"), good.sellPrice, ship?.let { Trade(good, it, buying = false) }) { trade = it }
            }
        }
        if (market.tradeGoods.isEmpty()) {
            GoodsNames(tr("Exports"), market.exports)
            GoodsNames(tr("Imports"), market.imports)
            GoodsNames(tr("Exchange"), market.exchange)
        }
        market.exports.forEach { good ->
            supplyChain[good.symbol]?.takeIf { it.isNotEmpty() }?.let { inputs ->
                Note(tr("{0} is made from {1}.", nameOf(good.symbol, good.name), inputs.joinToString { readableInline(it) }))
            }
        }
    }
    if (choosingShip) {
        ChoiceDialog(
            tr("Choose a trading ship"),
            ships.map { Choice(it.symbol, it.symbol, tr("Cargo {0} of {1}", it.cargo.units, it.cargo.capacity)) },
            tr("No ship matches the filter"),
            { selected = it },
        ) { choosingShip = false }
    }
    trade?.let { current ->
        val verb = if (current.buying) tr("Buy") else tr("Sell")
        UnitsDialog(
            "$verb ${readableInline(current.good.symbol)}",
            current.units,
            verb,
            { units ->
                val cargo = CargoRequest(current.good.symbol, units)
                if (current.buying) actions.buy(current.ship.symbol, cargo) else actions.sell(current.ship.symbol, cargo)
            },
            hint =
                tr(", {0} each", credits(if (current.buying) current.good.purchasePrice else current.good.sellPrice)) +
                    if (current.buying && current.good.symbol == FUEL) tr(". This fuel goes to the hold, not to the tank.") else "",
        ) { trade = null }
    }
}

@Composable
private fun PriceButton(
    label: String,
    price: Long,
    trade: Trade?,
    onTrade: (Trade) -> Unit,
) {
    OutlinedButton(
        onClick = { trade?.let(onTrade) },
        modifier = Modifier.widthIn(min = PRICE_WIDTH),
        enabled = trade != null && trade.units > 0,
        colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        contentPadding = PaddingValues(horizontal = Spacing.small),
    ) { Text("$label ${formatNumber(price)}") }
}

private fun supplyColor(supply: String) =
    when (supply) {
        "SCARCE" -> Accent.red
        "LIMITED" -> Accent.orange
        "MODERATE" -> Accent.yellow
        else -> Accent.green
    }

@Composable
private fun GoodsNames(
    label: String,
    goods: List<TradeGood>,
) {
    if (goods.isNotEmpty()) Fact(label, goods.joinToString { nameOf(it.symbol, it.name) })
}

@Composable
private fun ConstructionSection(
    construction: Construction,
    ships: List<Ship>,
    onSupply: (ShipCargoRequest) -> Unit,
) {
    Section(tr("Construction site")) {
        construction.materials.forEach { material ->
            val missing = material.required - material.fulfilled
            val ship = ships.firstOrNull { it.cargo.unitsOf(material.tradeSymbol) > 0 }.takeIf { missing > 0 }
            Meter(readable(material.tradeSymbol), material.fulfilled, material.required, Accent.green)
            ItemRow(tr("{0} units missing", formatNumber(missing.toLong())), "") {
                if (ship != null) {
                    val units = minOf(missing, ship.cargo.unitsOf(material.tradeSymbol))
                    FilledTonalButton(
                        onClick = { onSupply(ShipCargoRequest(ship.symbol, material.tradeSymbol, units)) },
                    ) { Text(tr("Supply from {0}", ship.symbol)) }
                }
            }
        }
        Note(tr("To supply materials, fly here with a ship that carries them."))
    }
}

private fun shipPurpose(type: String) =
    when (type) {
        "SHIP_PROBE" -> tr("Watches prices at markets. Needs no fuel, carries no cargo.")
        "SHIP_MINING_DRONE" -> tr("Extracts ore from asteroids.")
        "SHIP_SIPHON_DRONE" -> tr("Collects gas at gas giants.")
        "SHIP_SURVEYOR" -> tr("Finds the best deposits for mining ships.")
        "SHIP_ORE_HOUND" -> tr("A better mining ship with a larger hold.")
        "SHIP_LIGHT_SHUTTLE" -> tr("Carries small loads. A cheap start for trading.")
        "SHIP_LIGHT_HAULER" -> tr("Carries goods. Good for trading and contracts.")
        "SHIP_HEAVY_FREIGHTER", "SHIP_BULK_FREIGHTER" -> tr("Carries very large loads.")
        "SHIP_REFINING_FREIGHTER" -> tr("Turns ore into metal and carries it.")
        "SHIP_COMMAND_FRIGATE" -> tr("Does everything: mines, trades and explores.")
        "SHIP_EXPLORER" -> tr("Flies to other star systems.")
        "SHIP_INTERCEPTOR" -> tr("A fast armed ship.")
        else -> null
    }
