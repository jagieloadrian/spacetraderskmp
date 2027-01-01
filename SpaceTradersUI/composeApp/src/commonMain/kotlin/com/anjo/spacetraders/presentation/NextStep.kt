package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.BotTask
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.Delivery
import com.anjo.spacetraders.api.FlightMode
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.TradingPlace
import com.anjo.spacetraders.api.systemOf
import com.anjo.spacetraders.ui.WaypointKind
import kotlin.math.hypot
import kotlin.math.roundToInt

sealed interface NextStep {
    data class Accept(
        val contract: Contract,
    ) : NextStep

    data class WatchBot(
        val bot: Bot,
    ) : NextStep

    data class HandOver(
        val ship: Ship,
    ) : NextStep

    data class Wait(
        val ship: Ship,
    ) : NextStep

    data class Search(
        val delivery: Delivery,
    ) : NextStep

    data class NoSeller(
        val delivery: Delivery,
        val ship: Ship,
    ) : NextStep

    data class Extract(
        val delivery: Delivery,
        val ship: Ship,
    ) : NextStep

    data class EmptyHold(
        val ship: Ship,
    ) : NextStep

    data class FlyToSeller(
        val delivery: Delivery,
        val ship: Ship,
        val seller: TradingPlace,
    ) : NextStep

    data class Buy(
        val delivery: Delivery,
        val ship: Ship,
    ) : NextStep {
        val units = minOf(delivery.unitsLeft - ship.cargo.unitsOf(delivery.tradeSymbol), ship.cargo.capacity - ship.cargo.units)
    }

    data class FlyToCustomer(
        val delivery: Delivery,
        val ship: Ship,
        val customer: TradingPlace?,
    ) : NextStep

    data class Deliver(
        val contract: Contract,
        val delivery: Delivery,
        val ship: Ship,
    ) : NextStep

    data class Collect(
        val contract: Contract,
    ) : NextStep

    data class FlyToHeadquarters(
        val ship: Ship,
        val headquarters: String,
        val place: TradingPlace?,
    ) : NextStep

    data class AskForContract(
        val ship: Ship,
    ) : NextStep

    data class StartBot(
        val ship: Ship,
    ) : NextStep

    data object BuyShip : NextStep
}

const val CONTRACT_STEPS = 5

val NextStep.number: Int?
    get() =
        when (this) {
            is NextStep.Accept -> 1
            is NextStep.HandOver, is NextStep.Search, is NextStep.NoSeller, is NextStep.Extract, is NextStep.EmptyHold -> 2
            is NextStep.FlyToSeller, is NextStep.Buy -> 2
            is NextStep.FlyToCustomer -> 3
            is NextStep.Deliver -> 4
            is NextStep.Collect -> 5
            else -> null
        }

fun nextStep(
    dashboard: Dashboard,
    headquarters: String,
    places: List<TradingPlace>?,
): NextStep {
    val working = dashboard.bots.filter { it.active }
    val free = dashboard.ships.filter { ship -> working.none { it.shipSymbol == ship.symbol } }
    val contract = dashboard.contract
    val contractBot = working.firstOrNull { it.task == BotTask.CONTRACTS }
    val delivery = contract?.terms?.deliver?.firstOrNull { it.unitsLeft > 0 }
    val carriers =
        dashboard.ships.filter { ship ->
            ship.cargo.capacity > 0 && delivery?.let { systemOf(it.destinationSymbol) == ship.nav.systemSymbol } == true
        }
    return when {
        contractBot != null && contract != null -> NextStep.WatchBot(contractBot)
        contract?.accepted == false -> NextStep.Accept(contract)
        contract != null && delivery == null -> NextStep.Collect(contract)
        contract != null && delivery != null && carriers.isNotEmpty() -> deliveryStep(contract, delivery, carriers, free, places)
        contract == null && contractBot == null -> newContractStep(free, headquarters, places) ?: growthStep(free)
        else -> growthStep(free)
    }
}

private fun growthStep(free: List<Ship>) = free.firstOrNull()?.let { NextStep.StartBot(it) } ?: NextStep.BuyShip

private fun newContractStep(
    free: List<Ship>,
    headquarters: String,
    places: List<TradingPlace>?,
): NextStep? {
    val nearby = free.filter { it.cargo.capacity > 0 && it.nav.systemSymbol == systemOf(headquarters) }
    val ship = nearby.firstOrNull { it.nav.waypointSymbol == headquarters } ?: nearby.firstOrNull() ?: return null
    return when {
        ship.nav.isInTransit -> NextStep.Wait(ship)
        ship.nav.waypointSymbol == headquarters -> NextStep.AskForContract(ship)
        else -> NextStep.FlyToHeadquarters(ship, headquarters, places?.firstOrNull { it.waypointSymbol == headquarters })
    }
}

private fun deliveryStep(
    contract: Contract,
    delivery: Delivery,
    carriers: List<Ship>,
    free: List<Ship>,
    places: List<TradingPlace>?,
): NextStep {
    val good = delivery.tradeSymbol
    val (flying, waiting) = carriers.filter { it in free }.partition { it.nav.isInTransit }
    val needed = delivery.unitsLeft - flying.sumOf { it.cargo.unitsOf(good) }
    val arriving = flying.minByOrNull { it.nav.route.arrival }
    if (arriving != null && (needed <= 0 || waiting.isEmpty())) return NextStep.Wait(arriving)
    val ship = waiting.maxByOrNull { it.cargo.unitsOf(good) } ?: return NextStep.HandOver(carriers.first())
    val here = ship.nav.waypointSymbol
    val carried = ship.cargo.unitsOf(good)
    val isFull = ship.cargo.units >= ship.cargo.capacity
    val seller = places?.nearest(ship) { good in it.sells }
    return when {
        carried > 0 && here == delivery.destinationSymbol -> {
            NextStep.Deliver(contract, delivery, ship)
        }

        carried >= needed || (carried > 0 && isFull) -> {
            NextStep.FlyToCustomer(delivery, ship, places?.firstOrNull { it.waypointSymbol == delivery.destinationSymbol })
        }

        isFull -> {
            NextStep.EmptyHold(ship)
        }

        places == null -> {
            NextStep.Search(delivery)
        }

        seller == null && ship.canMineHere -> {
            NextStep.Extract(delivery, ship)
        }

        seller == null -> {
            NextStep.NoSeller(delivery, ship)
        }

        seller.waypointSymbol == here -> {
            NextStep.Buy(delivery, ship)
        }

        else -> {
            NextStep.FlyToSeller(delivery, ship, seller)
        }
    }
}

private val Ship.canMineHere
    get() = canExtract && WaypointKind.of(nav.route.destination.type).isMined

val Ship.isReadyToMine
    get() = canMineHere && !nav.isInTransit && cargo.units < cargo.capacity

val Ship.canExtract
    get() = mounts.any { it.symbol.startsWith("MOUNT_MINING_LASER") }

fun List<TradingPlace>.nearest(
    ship: Ship,
    matches: (TradingPlace) -> Boolean,
) = filter { systemOf(it.waypointSymbol) == ship.nav.systemSymbol && matches(it) }.minByOrNull { ship.distanceTo(it.x, it.y) }

fun Ship.distanceTo(
    x: Int,
    y: Int,
) = hypot((nav.route.destination.x - x).toFloat(), (nav.route.destination.y - y).toFloat()).roundToInt()

fun fuelNeeded(
    ship: Ship,
    distance: Int,
) = when {
    ship.fuel.capacity == 0 -> 0
    ship.nav.flightMode == FlightMode.DRIFT -> 1
    ship.nav.flightMode == FlightMode.BURN -> maxOf(distance * 2, 1)
    else -> maxOf(distance, 1)
}
