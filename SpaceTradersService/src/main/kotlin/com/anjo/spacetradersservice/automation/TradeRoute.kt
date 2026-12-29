package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.model.MarketPrice

private const val HANDLING_DISTANCE = 15

data class TradeRoute(
    val good: String,
    val from: String,
    val to: String,
    val units: Int,
    val profit: Int,
)

fun bestRoute(
    prices: List<MarketPrice>,
    map: SystemMap,
    here: String,
    capacity: Int,
    budget: Int,
): TradeRoute? =
    prices
        .groupBy { it.tradeSymbol }
        .values
        .flatMap { offers -> offers.flatMap { source -> offers.mapNotNull { target -> route(source, target, capacity, budget) } } }
        .maxByOrNull { route ->
            route.profit / (map.distance(here, route.from) + map.distance(route.from, route.to) + HANDLING_DISTANCE)
        }

private fun route(
    source: MarketPrice,
    target: MarketPrice,
    capacity: Int,
    budget: Int,
): TradeRoute? {
    val margin = target.sellPrice - source.purchasePrice
    if (margin <= 0 || source.purchasePrice <= 0) return null
    val units = minOf(source.tradeVolume, capacity, budget / source.purchasePrice)
    if (units == 0) return null
    return TradeRoute(source.tradeSymbol, source.waypointSymbol, target.waypointSymbol, units, margin * units)
}
