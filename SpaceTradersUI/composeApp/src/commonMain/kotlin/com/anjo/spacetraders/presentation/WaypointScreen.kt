package com.anjo.spacetraders.presentation

import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.ScreenColumn
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.UnitsDialog
import com.anjo.spacetraders.ui.credits
import com.anjo.spacetraders.ui.formatNumber
import com.anjo.spacetraders.ui.readable
import com.anjo.spacetraders.ui.readableInline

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
) {
    LoadableContent(state, actions::refresh) { current ->
        ScreenColumn {
            Section(readable(current.waypoint.type)) {
                Fact("Position", "${current.waypoint.x}, ${current.waypoint.y}")
                Fact(
                    "Traits",
                    current.waypoint.traits
                        .joinToString { it.name }
                        .ifEmpty { "None known" },
                )
                OutlinedButton(onClick = { onOpenSystem(current.waypoint.systemSymbol) }) {
                    Text("Open system ${current.waypoint.systemSymbol}")
                }
            }
            current.shipyard?.let { ShipyardSection(it, actions::buyShip) }
            current.market?.let { MarketSection(it, current.dockedShips, current.supplyChain, actions) }
            current.construction?.let { ConstructionSection(it, current.dockedShips, actions::supply) }
            current.jumpGate?.let { gate ->
                Section("Jump gate") {
                    Note("Select a connection to see the waypoint. A ship in orbit here can jump to it.")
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
    Section("Shipyard") {
        if (shipyard.ships.isEmpty()) {
            Note("Prices are visible only when one of your ships is here.")
            shipyard.shipTypes.forEach { ItemRow(readable(it.type), "") }
        }
        shipyard.ships.forEach { offer ->
            ItemRow(offer.name, "${credits(offer.purchasePrice)}. ${offer.description}") {
                Button(onClick = { buying = offer }) { Text("Buy ship") }
            }
        }
    }
    buying?.let { offer ->
        ConfirmDialog(
            "Buy ${offer.name}?",
            "The ship costs ${credits(offer.purchasePrice)}. Selling it back returns only a part of the price.",
            "Buy ship",
            { onBuy(offer.type) },
        ) { buying = null }
    }
}

@Composable
private fun MarketSection(
    market: Market,
    ships: List<Ship>,
    supplyChain: Map<String, List<String>>,
    actions: WaypointViewModel,
) {
    var selected by remember { mutableStateOf<String?>(null) }
    var choosingShip by remember { mutableStateOf(false) }
    var trade by remember { mutableStateOf<Trade?>(null) }
    val ship = ships.firstOrNull { it.symbol == selected } ?: ships.firstOrNull()
    Section("Market") {
        if (market.tradeGoods.isEmpty()) {
            Note("Prices are visible only when one of your ships is here.")
        } else if (ship == null) {
            Note("Dock a ship here to trade.")
        } else {
            Fact("Trading ship", "${ship.symbol}, cargo ${ship.cargo.units} of ${ship.cargo.capacity}")
            if (ships.size > 1) OutlinedButton(onClick = { choosingShip = true }) { Text("Change ship") }
        }
        market.tradeGoods.forEach { good ->
            ItemRow(
                readable(good.symbol),
                "Buy ${formatNumber(good.purchasePrice)}, sell ${formatNumber(good.sellPrice)}. " +
                    "${readable(good.type)}, supply ${readableInline(good.supply)}",
            ) {
                if (ship != null) {
                    listOf(Trade(good, ship, buying = true), Trade(good, ship, buying = false))
                        .filter { it.units > 0 }
                        .forEach { option ->
                            TextButton(onClick = { trade = option }) { Text(if (option.buying) "Buy" else "Sell") }
                        }
                }
            }
        }
        if (market.tradeGoods.isEmpty()) {
            GoodsNames("Exports", market.exports)
            GoodsNames("Imports", market.imports)
            GoodsNames("Exchange", market.exchange)
        }
        market.exports.forEach { good ->
            supplyChain[good.symbol]?.takeIf { it.isNotEmpty() }?.let { inputs ->
                Note("${good.name} is made from ${inputs.joinToString { readableInline(it) }}.")
            }
        }
    }
    if (choosingShip) {
        ChoiceDialog(
            "Choose a trading ship",
            ships.map { Choice(it.symbol, it.symbol, "Cargo ${it.cargo.units} of ${it.cargo.capacity}") },
            "No ship matches the filter",
            { selected = it },
        ) { choosingShip = false }
    }
    trade?.let { current ->
        val verb = if (current.buying) "Buy" else "Sell"
        UnitsDialog(
            "$verb ${readableInline(current.good.symbol)}",
            current.units,
            verb,
            { units ->
                val cargo = CargoRequest(current.good.symbol, units)
                if (current.buying) actions.buy(current.ship.symbol, cargo) else actions.sell(current.ship.symbol, cargo)
            },
        ) { trade = null }
    }
}

@Composable
private fun GoodsNames(
    label: String,
    goods: List<TradeGood>,
) {
    if (goods.isNotEmpty()) Fact(label, goods.joinToString { it.name })
}

@Composable
private fun ConstructionSection(
    construction: Construction,
    ships: List<Ship>,
    onSupply: (ShipCargoRequest) -> Unit,
) {
    Section("Construction site") {
        construction.materials.forEach { material ->
            val missing = material.required - material.fulfilled
            val ship = ships.firstOrNull { it.cargo.unitsOf(material.tradeSymbol) > 0 }.takeIf { missing > 0 }
            Meter(readable(material.tradeSymbol), material.fulfilled, material.required, Accent.green)
            ItemRow("${formatNumber(missing.toLong())} units missing", "") {
                if (ship != null) {
                    val units = minOf(missing, ship.cargo.unitsOf(material.tradeSymbol))
                    FilledTonalButton(
                        onClick = { onSupply(ShipCargoRequest(ship.symbol, material.tradeSymbol, units)) },
                    ) { Text("Supply from ${ship.symbol}") }
                }
            }
        }
        Note("To supply materials, dock a ship that carries them here.")
    }
}
