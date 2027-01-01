package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Contract
import com.anjo.spacetradersservice.generated.models.ContractDeliverGood
import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.service.MarketPriceService
import com.anjo.spacetradersservice.utils.systemOf
import org.springframework.stereotype.Component
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

private val PRICE_WAIT = 15.minutes
private val IDLE_WAIT = 1.hours

@Component
class ContractRoutine(
    private val operations: ShipOperations,
    private val atlas: SystemAtlas,
    private val prices: MarketPriceService,
    private val seller: CargoSeller,
    private val desk: ContractDesk,
    private val mining: MiningRoutine,
) : BotRoutine {
    override val task = BotTask.CONTRACTS

    override suspend fun step(
        ship: Ship,
        token: String,
    ): BotStep {
        if (ship.cargo.capacity == 0) return BotStep("The ship has no cargo hold", IDLE_WAIT)
        val contracts = operations.contracts(token)
        val contract = desk.active(contracts) ?: return obtain(ship, contracts, token)
        val delivery = contract.openDelivery() ?: return desk.fulfill(contract, token)
        if (!delivery.isWithinReachOf(ship)) {
            return BotStep("The contract needs a ship in the system ${systemOf(delivery.destinationSymbol)}", IDLE_WAIT)
        }

        val carried = ship.unitsOf(delivery.tradeSymbol)
        val enough = carried >= minOf(delivery.unitsLeft, ship.cargo.capacity)
        if (enough || (carried > 0 && ship.freeSpace == 0)) return desk.deliver(ship, contract, delivery, token)

        val supplier = supplier(ship, delivery.tradeSymbol)
        return when {
            supplier != null &&
                !(
                    canMine(
                        ship,
                        delivery,
                    ) && isKnownOverpriced(ship, contract, delivery, supplier)
                )
            -> buy(ship, contract, delivery, supplier, token)

            canMine(ship, delivery) -> mining.step(ship, token)

            else -> BotStep("No market in this system sells ${delivery.tradeSymbol}", IDLE_WAIT)
        }
    }

    private suspend fun obtain(
        ship: Ship,
        contracts: List<Contract>,
        token: String,
    ): BotStep {
        val now = OffsetDateTime.now()
        val offered = contracts.firstOrNull { !it.accepted && it.deadlineToAccept?.isAfter(now) != false }
        if (offered != null) {
            operations.accept(offered, token)
            return BotStep("Accepted a contract for ${offered.terms.payment.onAccepted} credits")
        }
        val headquarters = operations.agent(token).headquarters
        if (systemOf(headquarters) != ship.nav.systemSymbol) {
            return BotStep("New contracts are offered in the system ${systemOf(headquarters)}", IDLE_WAIT)
        }
        if (headquarters != ship.nav.waypointSymbol) return operations.travel(ship, headquarters, token)
        operations.dock(ship, token)
        val contract = operations.negotiate(ship, token)
        return BotStep("Negotiated a contract with ${contract.factionSymbol}")
    }

    private suspend fun buy(
        ship: Ship,
        contract: Contract,
        delivery: ContractDeliverGood,
        supplier: String,
        token: String,
    ): BotStep {
        val good = delivery.tradeSymbol
        seller.unload(ship, token, keep = good)?.let { return it }
        if (supplier != ship.nav.waypointSymbol) return operations.travel(ship, supplier, token)

        operations.dock(ship, token)
        val offer =
            operations
                .market(supplier, token)
                .tradeGoods
                .orEmpty()
                .firstOrNull { it.symbol.value == good }
                ?: return BotStep("$supplier does not sell $good now", PRICE_WAIT)
        if (isOverpriced(offer.purchasePrice, contract, delivery)) {
            if (canMine(ship, delivery)) return mining.step(ship, token)
            return BotStep("$good costs more than the contract pays, waiting for a lower price", PRICE_WAIT)
        }
        if (ship.freeSpace == 0) return BotStep("The hold is full of equipment", PRICE_WAIT)
        val needed = minOf(delivery.unitsLeft - ship.unitsOf(good), ship.freeSpace, offer.tradeVolume)
        val units = minOf(needed.toLong(), operations.agent(token).credits / offer.purchasePrice).toInt()
        if (units == 0) return BotStep("Not enough credits to buy $good", PRICE_WAIT)
        val cost = operations.buy(ship, good, units, token)
        return BotStep("Bought $units $good for $cost credits")
    }

    private fun isOverpriced(
        price: Int,
        contract: Contract,
        delivery: ContractDeliverGood,
    ): Boolean {
        val payment = contract.terms.payment
        return price.toLong() * delivery.unitsLeft > payment.onAccepted + payment.onFulfilled
    }

    private suspend fun isKnownOverpriced(
        ship: Ship,
        contract: Contract,
        delivery: ContractDeliverGood,
        supplier: String,
    ): Boolean =
        prices
            .inSystem(ship.nav.systemSymbol)
            .firstOrNull { it.waypointSymbol == supplier && it.tradeSymbol == delivery.tradeSymbol }
            ?.let { isOverpriced(it.purchasePrice, contract, delivery) } == true

    private fun canMine(
        ship: Ship,
        delivery: ContractDeliverGood,
    ) = ship.canExtract() && isExtracted(delivery.tradeSymbol)

    private suspend fun supplier(
        ship: Ship,
        good: String,
    ): String? {
        val map = atlas.map(ship.nav.systemSymbol)
        val sellers = map.posts.filter { it.sells(good) }.map { it.waypoint.symbol }
        val cheapestKnown =
            prices
                .inSystem(ship.nav.systemSymbol)
                .filter { it.tradeSymbol == good && it.waypointSymbol in sellers }
                .minByOrNull { it.purchasePrice }
        return cheapestKnown?.waypointSymbol ?: sellers.minByOrNull { map.distance(ship.nav.waypointSymbol, it) }
    }
}
