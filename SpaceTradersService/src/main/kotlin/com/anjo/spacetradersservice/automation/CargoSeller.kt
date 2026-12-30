package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.service.MarketPriceService
import org.springframework.stereotype.Component
import kotlin.time.Duration.Companion.minutes

private val NO_BUYER_WAIT = 30.minutes
private val EXTRACTED_GOODS =
    setOf("QUARTZ_SAND", "SILICON_CRYSTALS", "PRECIOUS_STONES", "DIAMONDS", "ICE_WATER", "AMMONIA_ICE")
private val SIPHONED_GOODS = setOf("HYDROCARBON", "LIQUID_HYDROGEN", "LIQUID_NITROGEN")

fun isExtracted(good: String): Boolean = good.endsWith("_ORE") || good in EXTRACTED_GOODS

private fun isEquipment(good: String): Boolean = good.startsWith("MOUNT_") || good.startsWith("MODULE_")

@Component
class CargoSeller(
    private val operations: ShipOperations,
    private val atlas: SystemAtlas,
    private val prices: MarketPriceService,
) {
    suspend fun unload(
        ship: Ship,
        token: String,
        keep: String? = null,
    ): BotStep? {
        val goods =
            ship.cargo.inventory
                .map { it.symbol.value }
                .filter { it != keep && !isEquipment(it) }
        if (goods.isEmpty()) return null
        val map = atlas.map(ship.nav.systemSymbol)
        val target = goods.firstNotNullOfOrNull { bestBuyer(it, ship, map) } ?: return dropUnsellable(ship, goods, token)
        if (target != ship.nav.waypointSymbol) return operations.travel(ship, target, token)

        operations.dock(ship, token)
        val market = operations.market(target, token)
        val income =
            goods.sumOf { sellable ->
                val offer = market.tradeGoods.orEmpty().firstOrNull { it.symbol.value == sellable }
                if (offer == null) 0 else sellAll(ship, sellable, offer.tradeVolume, token)
            }
        operations.market(target, token)
        return BotStep("Sold cargo at $target for $income credits")
    }

    private suspend fun sellAll(
        ship: Ship,
        good: String,
        tradeVolume: Int,
        token: String,
    ): Int {
        var left = ship.unitsOf(good)
        var income = 0
        while (left > 0) {
            val units = minOf(left, tradeVolume)
            income += operations.sell(ship, good, units, token)
            left -= units
        }
        return income
    }

    private suspend fun bestBuyer(
        good: String,
        ship: Ship,
        map: SystemMap,
    ): String? {
        val candidates =
            map.posts
                .filter { it.trades(good) }
                .map { it.waypoint.symbol }
                .toSet()
        val bestKnown =
            prices
                .inSystem(ship.nav.systemSymbol)
                .filter { it.tradeSymbol == good && it.waypointSymbol in candidates }
                .maxByOrNull { it.sellPrice }
        if (bestKnown != null) return bestKnown.waypointSymbol
        val importers = map.posts.filter { good in it.imports }.map { it.waypoint.symbol }
        return importers
            .ifEmpty { candidates }
            .minByOrNull { map.distance(ship.nav.waypointSymbol, it) }
    }

    private suspend fun dropUnsellable(
        ship: Ship,
        goods: List<String>,
        token: String,
    ): BotStep? {
        val good = goods.firstOrNull { isExtracted(it) || it in SIPHONED_GOODS }
        if (good == null) {
            return if (ship.freeSpace > 0) null else BotStep("No market in this system buys ${goods.first()}", NO_BUYER_WAIT)
        }
        operations.jettison(ship, good, ship.unitsOf(good), token)
        return BotStep("Dropped $good, no market in this system buys it")
    }
}
