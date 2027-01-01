package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Contract
import com.anjo.spacetradersservice.generated.models.ContractDeliverGood
import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.utils.systemOf
import org.springframework.stereotype.Component
import java.time.OffsetDateTime

val ContractDeliverGood.unitsLeft: Int get() = unitsRequired - unitsFulfilled

fun ContractDeliverGood.isWithinReachOf(ship: Ship): Boolean = systemOf(destinationSymbol) == ship.nav.systemSymbol

fun Contract.openDelivery(): ContractDeliverGood? = terms.deliver.orEmpty().firstOrNull { it.unitsLeft > 0 }

@Component
class ContractDesk(
    private val operations: ShipOperations,
) {
    fun active(contracts: List<Contract>): Contract? =
        contracts.firstOrNull { it.accepted && !it.fulfilled && it.terms.deadline.isAfter(OffsetDateTime.now()) }

    suspend fun wantedGood(
        ship: Ship,
        token: String,
    ): String? = active(operations.contracts(token))?.openDelivery()?.takeIf { it.isWithinReachOf(ship) }?.tradeSymbol

    suspend fun deliverCarried(
        ship: Ship,
        token: String,
    ): BotStep? {
        val contract = active(operations.contracts(token)) ?: return null
        val delivery =
            contract.terms.deliver
                .orEmpty()
                .firstOrNull { it.unitsLeft > 0 && it.isWithinReachOf(ship) && ship.unitsOf(it.tradeSymbol) > 0 }
        return delivery?.let { deliver(ship, contract, it, token) }
    }

    suspend fun deliver(
        ship: Ship,
        contract: Contract,
        delivery: ContractDeliverGood,
        token: String,
    ): BotStep {
        if (ship.nav.waypointSymbol != delivery.destinationSymbol) {
            return operations.travel(ship, delivery.destinationSymbol, token)
        }
        operations.dock(ship, token)
        val units = minOf(delivery.unitsLeft, ship.unitsOf(delivery.tradeSymbol))
        val updated = operations.deliver(contract, ship, delivery.tradeSymbol, units, token)
        if (updated.openDelivery() != null) return BotStep("Delivered $units ${delivery.tradeSymbol}")
        return fulfill(updated, token)
    }

    suspend fun fulfill(
        contract: Contract,
        token: String,
    ): BotStep {
        operations.fulfill(contract, token)
        return BotStep("Contract fulfilled for ${contract.terms.payment.onFulfilled} credits")
    }
}
