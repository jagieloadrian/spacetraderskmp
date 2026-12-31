package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.generated.models.ShipNavStatus
import com.anjo.spacetradersservice.generated.models.ShipRefineRequest.Produce
import com.anjo.spacetradersservice.model.BotTask
import org.springframework.stereotype.Component
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private const val BATCH = 100
private val IDLE_WAIT = 1.hours
private val SUPPLY_WAIT = 15.seconds

private val Produce.input: String get() = if (this == Produce.FUEL) "HYDROCARBON" else "${value}_ORE"

private val Produce.module: String get() = if (this == Produce.FUEL) "MODULE_FUEL_REFINERY" else "MODULE_ORE_REFINERY"

private fun Ship.products(): List<Produce> =
    Produce.entries.filter { product -> modules.any { it.symbol.value.startsWith(product.module) } }

@Component
class RefiningRoutine(
    private val operations: ShipOperations,
    private val seller: CargoSeller,
    private val contracts: ContractDesk,
    private val mining: MiningRoutine,
    private val siphoning: SiphonRoutine,
) : BotRoutine {
    override val task = BotTask.REFINING

    override suspend fun step(
        ship: Ship,
        token: String,
    ): BotStep {
        val products = ship.products()
        if (products.isEmpty() || ship.cargo.capacity < BATCH) {
            return BotStep("The ship needs a refinery and a hold for $BATCH units", IDLE_WAIT)
        }
        val ordered = contracts.active(operations.contracts(token))?.openDelivery()?.tradeSymbol
        val usable = products.filter { it.input != ordered }
        usable.firstOrNull { ship.unitsOf(it.input) >= BATCH }?.let { return refine(ship, it, token) }
        return when {
            ship.canExtract() && usable.any { it != Produce.FUEL } -> mining.step(ship, token)
            ship.canSiphon() && Produce.FUEL in usable -> siphoning.step(ship, token)
            else -> collect(ship, usable.map { it.input }, token)
        }
    }

    private suspend fun refine(
        ship: Ship,
        product: Produce,
        token: String,
    ): BotStep {
        val cooldown = ship.cooldown.remainingSeconds
        if (cooldown > 0) return BotStep("Waiting for the cooldown", (cooldown + 1).seconds)
        val result = operations.refine(ship, product, token)
        val made = result.produced.sumOf { it.units }
        return BotStep("Refined $made ${product.value} from $BATCH ${product.input}", (result.cooldown.remainingSeconds + 1).seconds)
    }

    private suspend fun collect(
        ship: Ship,
        inputs: List<String>,
        token: String,
    ): BotStep {
        val focus = inputs.filter { ship.unitsOf(it) > 0 }.maxByOrNull { ship.unitsOf(it) }
        val carried = focus?.let { ship.unitsOf(it) } ?: 0
        if (ship.freeSpace + carried < BATCH) {
            val unloading = contracts.deliverCarried(ship, token) ?: seller.unload(ship, token)
            return unloading ?: BotStep("The hold is full of equipment", IDLE_WAIT)
        }
        val wanted = focus?.let(::listOf) ?: inputs
        val suppliers =
            operations
                .ships(token)
                .filter { it.symbol != ship.symbol && it.nav.systemSymbol == ship.nav.systemSymbol }
                .filter { it.nav.status == ShipNavStatus.IN_ORBIT && (it.canExtract() || it.canSiphon()) }
        val loads =
            suppliers
                .flatMap { supplier ->
                    wanted.map { supplier to it }
                }.filter { (supplier, good) -> supplier.unitsOf(good) > 0 }
        val here = loads.filter { (supplier, _) -> supplier.nav.waypointSymbol == ship.nav.waypointSymbol }
        val (supplier, good) =
            (here.ifEmpty { loads }).maxByOrNull { (supplier, good) -> supplier.unitsOf(good) }
                ?: return BotStep("Waiting for goods to refine from your mining ships", SUPPLY_WAIT)
        if (supplier.nav.waypointSymbol != ship.nav.waypointSymbol) {
            return operations.travel(ship, supplier.nav.waypointSymbol, token)
        }
        operations.orbit(ship, token)
        val units = minOf(supplier.unitsOf(good), BATCH - ship.unitsOf(good))
        operations.transfer(supplier, ship, good, units, token)
        return BotStep("Took $units $good from ${supplier.symbol}")
    }
}
