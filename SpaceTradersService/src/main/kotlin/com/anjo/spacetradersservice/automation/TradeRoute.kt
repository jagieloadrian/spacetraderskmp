package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.model.MarketPrice
import kotlin.math.ceil

private const val HANDLING_DISTANCE = 15
private const val FUEL = "FUEL"
private const val FUEL_UNIT = 100.0
private const val USUAL_FUEL_PRICE = 72

data class Trip(
    val distance: Double,
    val toll: Int = 0,
)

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
): TradeRoute? = bestRoute(prices, here, capacity, budget) { from, to -> Trip(map.distance(from, to)) }

fun bestRoute(
    prices: List<MarketPrice>,
    here: String,
    capacity: Int,
    budget: Int,
    trip: (String, String) -> Trip,
): TradeRoute? {
    val fuelPrice = (prices.filter { it.tradeSymbol == FUEL }.minOfOrNull { it.purchasePrice } ?: USUAL_FUEL_PRICE) / FUEL_UNIT

    fun distance(route: TradeRoute) = trip(here, route.from).distance + trip(route.from, route.to).distance

    fun toll(route: TradeRoute) = trip(here, route.from).toll + trip(route.from, route.to).toll
    return prices
        .filter { !isEquipment(it.tradeSymbol) }
        .groupBy { it.tradeSymbol }
        .values
        .flatMap { offers -> offers.flatMap { source -> offers.mapNotNull { target -> route(source, target, capacity, budget) } } }
        .filter { toll(it) <= budget }
        .map { it.copy(profit = it.profit - ceil(distance(it) * fuelPrice).toInt() - toll(it)) }
        .filter { it.profit > 0 }
        .maxByOrNull { it.profit / (distance(it) + HANDLING_DISTANCE) }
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
