package com.anjo.spacetradersserver

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.time.DurationUnit

private const val RECOVERY_PER_HOUR = 0.5
private const val SUPPLY_PER_VOLUME = 4.0
private const val SELL_SHARE = 0.485
private const val EXCHANGE_FEE = 4
private const val EXCHANGE_SELL_SHARE = 0.95
private const val KEPT_TRANSACTIONS = 20
private const val FULL_SUPPLY = 100.0
private const val INPUT_WEIGHT = 0.6
private const val STARVED_INPUT = 10.0
private val SUPPLY_LEVELS = listOf("SCARCE", "LIMITED", "MODERATE", "HIGH", "ABUNDANT")

fun supplyLevel(supply: Double) = SUPPLY_LEVELS[(supply / (FULL_SUPPLY / SUPPLY_LEVELS.size)).toInt().coerceIn(SUPPLY_LEVELS.indices)]

private fun scarcity(supply: Double) = 1.6 - 1.2 * supply / FULL_SUPPLY

private fun purchasePrice(good: GoodState): Int {
    val balance = scarcity(good.supply) / scarcity(equilibrium(good.type))
    return ceil(Catalog.price(good.symbol, good.type) * good.quality * balance).toInt()
}

private fun sellPrice(good: GoodState): Int {
    val price = purchasePrice(good)
    val sold =
        if (good.type ==
            "EXCHANGE"
        ) {
            minOf(price - EXCHANGE_FEE, floor(price * EXCHANGE_SELL_SHARE).toInt())
        } else {
            floor(price * SELL_SHARE).toInt()
        }
    return sold.coerceAtLeast(1)
}

private fun inputSupply(
    good: GoodState,
    goods: List<GoodState>,
): Double? {
    val inputs = Catalog.supplyChain[good.symbol].orEmpty()
    return goods
        .filter { it.type == "IMPORT" && it.symbol in inputs }
        .map { it.supply }
        .takeIf { it.isNotEmpty() }
        ?.average()
}

private fun target(
    good: GoodState,
    goods: List<GoodState>,
): Double {
    val inputs = if (good.type == "EXPORT") inputSupply(good, goods) else null
    return equilibrium(good.type) + (if (inputs == null) 0.0 else (inputs - equilibrium("IMPORT")) * INPUT_WEIGHT)
}

fun Turn.marketGoods(symbol: String): List<GoodState> {
    val goods = find(Kinds.market, symbol)?.goods ?: notFound("Market at $symbol")
    val (exports, others) = goods.partition { it.type == "EXPORT" }
    val settled = others.map { settle(it, others) }
    return exports.map { settle(it, settled) } + settled
}

private fun Turn.settle(
    good: GoodState,
    goods: List<GoodState>,
): GoodState {
    val hours = (now - good.updatedAt).toDouble(DurationUnit.HOURS) * settings.timeScale
    val target = target(good, goods).coerceIn(0.0, FULL_SUPPLY)
    return good.copy(supply = target + (good.supply - target) * exp(-hours * RECOVERY_PER_HOUR), updatedAt = now)
}

private fun activity(
    good: GoodState,
    goods: List<GoodState>,
): String? {
    if (good.type == "EXCHANGE") return null
    if (good.type == "EXPORT" && (inputSupply(good, goods) ?: FULL_SUPPLY) < STARVED_INPUT) return "RESTRICTED"
    return when (abs(good.supply - target(good, goods))) {
        in 0.0..8.0 -> "WEAK"
        in 8.0..20.0 -> "GROWING"
        else -> "STRONG"
    }
}

fun Turn.market(
    symbol: String,
    viewer: String?,
): Market {
    waypoint(symbol)
    val goods = marketGoods(symbol)

    fun listed(type: String) = goods.filter { it.type == type }.map { described(it.symbol) }
    val present = viewer != null && fleet(viewer).any { it.nav.waypointSymbol == symbol && it.nav.status != "IN_TRANSIT" }
    if (!present) return Market(symbol, listed("EXPORT"), listed("IMPORT"), listed("EXCHANGE"))
    val offers =
        goods.map {
            MarketTradeGood(
                it.symbol,
                it.type,
                Catalog.tradeVolume(it.symbol, it.type),
                supplyLevel(it.supply),
                activity(it, goods),
                purchasePrice(it),
                sellPrice(it),
            )
        }
    val transactions = checkNotNull(find(Kinds.market, symbol)).transactions
    return Market(symbol, listed("EXPORT"), listed("IMPORT"), listed("EXCHANGE"), transactions, offers)
}

private fun Turn.trade(
    ship: Ship,
    good: String,
    units: Int,
    type: String,
): MarketTransaction {
    val waypoint = ship.nav.waypointSymbol
    val goods = marketGoods(waypoint)
    val offer = goods.firstOrNull { it.symbol == good }
    if (offer == null) gameError(if (type == "PURCHASE") 4601 else 4602, "The market at $waypoint does not trade $good")
    val volume = Catalog.tradeVolume(good, offer.type)
    if (units > volume) gameError(4604, "The market trades at most $volume $good at once, $units were requested")
    val price = if (type == "PURCHASE") purchasePrice(offer) else sellPrice(offer)
    val change = SUPPLY_PER_VOLUME * units / volume * (if (type == "PURCHASE") -1 else 1)
    val updated = goods.map { if (it.symbol == good) it.copy(supply = (it.supply + change).coerceIn(0.0, FULL_SUPPLY)) else it }
    val transaction = transaction(ship, good, type, units, price)
    val previous = checkNotNull(find(Kinds.market, waypoint)).transactions
    put(Kinds.market, waypoint, MarketRecord(updated, (listOf(transaction) + previous).take(KEPT_TRANSACTIONS)))
    return transaction
}

fun Turn.transaction(
    ship: Ship,
    good: String,
    type: String,
    units: Int,
    price: Int,
) = MarketTransaction(ship.nav.waypointSymbol, ship.symbol, good, type, units, price, units * price, now)

fun Turn.buy(
    ship: Ship,
    good: String,
    units: Int,
): Pair<Agent, MarketTransaction> {
    val transaction = trade(ship, good, units, "PURCHASE")
    return pay(ship.owner, transaction.totalPrice) to transaction
}

data class Trade(
    val ship: Ship,
    val agent: Agent,
    val transaction: MarketTransaction,
)

fun Turn.purchase(
    ship: Ship,
    good: String,
    units: Int,
): Trade {
    ship.requireDocked()
    val loaded = ship.load(good, units)
    val (agent, transaction) = buy(ship, good, units)
    return Trade(save(loaded), agent, transaction)
}

fun Turn.sell(
    ship: Ship,
    good: String,
    units: Int,
): Trade {
    ship.requireDocked()
    val unloaded = ship.unload(good, units)
    val transaction = trade(ship, good, units, "SELL")
    return Trade(save(unloaded), earn(ship.owner, transaction.totalPrice), transaction)
}
