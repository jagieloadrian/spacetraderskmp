package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Module
import com.anjo.spacetradersserver.model.Mount
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.ServiceTransaction
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.ShipTypeReference
import com.anjo.spacetradersserver.model.Shipyard
import com.anjo.spacetradersserver.model.ShipyardCrew
import com.anjo.spacetradersserver.model.ShipyardShip
import com.anjo.spacetradersserver.model.ShipyardTransaction
import kotlin.math.roundToInt

private const val MODIFICATION_FEE = 100
private const val SHIP_MARKUP = 1.1
private const val SCRAP_SHARE = 0.87
private const val INTEGRITY_LOSS = 0.02
private const val REPAIR_SHARE = 0.2
private const val KEPT_TRANSACTIONS = 20

private fun Turn.isPresent(
    owner: String,
    waypoint: String,
) = fleet(owner).any { it.nav.waypointSymbol == waypoint && it.nav.status != NavStatus.IN_TRANSIT }

private fun shipPrice(model: ShipModel) = (model.value * SHIP_MARKUP).roundToInt()

fun Turn.shipyard(
    symbol: String,
    viewer: String?,
): Shipyard {
    waypoint(symbol)
    val record = find(Kinds.shipyard, symbol) ?: notFound("Shipyard at $symbol")
    val types = record.types.map(::ShipTypeReference)
    if (viewer == null || !isPresent(viewer, symbol)) return Shipyard(symbol, types, modificationsFee = MODIFICATION_FEE)
    val ships =
        record.types.map { type ->
            val model = Catalog.ships.getValue(type)
            val text = described(type, "Ship")
            ShipyardShip(
                type,
                text.name,
                text.description,
                "MODERATE",
                shipPrice(model),
                model.frame,
                model.reactor,
                model.engine,
                model.modules,
                model.mounts,
                ShipyardCrew(model.crew, model.crew),
            )
        }
    return Shipyard(symbol, types, record.transactions, ships, MODIFICATION_FEE)
}

data class BoughtShip(
    val agent: Agent,
    val ship: Ship,
    val transaction: ShipyardTransaction,
)

fun Turn.purchaseShip(
    owner: String,
    type: String,
    at: String,
): BoughtShip {
    if (type !in Catalog.ships) invalidInput("Ship type $type does not exist")
    if (!isPresent(owner, at)) gameError(4245, "One of your ships must be at $at")
    val record = find(Kinds.shipyard, at)
    if (record == null || type !in record.types) gameError(4605, "The shipyard at $at does not sell $type")
    val price = shipPrice(Catalog.ships.getValue(type))
    pay(owner, price, 4216)
    val ship = buildShip(owner, type, at, NavStatus.DOCKED)
    val transaction = ShipyardTransaction(at, ship.symbol, type, price, owner, now)
    put(Kinds.shipyard, at, record.copy(transactions = (listOf(transaction) + record.transactions).take(KEPT_TRANSACTIONS)))
    return BoughtShip(agent(owner).agent, ship, transaction)
}

data class Serviced(
    val ship: Ship,
    val agent: Agent,
    val transaction: ServiceTransaction,
)

private fun Turn.requireShipyard(
    ship: Ship,
    code: Int,
) {
    ship.requireDocked()
    if (find(Kinds.shipyard, ship.nav.waypointSymbol) == null) gameError(code, "Ship ${ship.symbol} is not at a waypoint with a shipyard")
}

private fun Ship.requireBalance() {
    val requirements = listOf(frame.requirements, engine.requirements) + modules.map { it.requirements } + mounts.map { it.requirements }
    val power = requirements.sumOf { it.power }
    if (power > reactor.powerOutput) gameError(4249, "The reactor gives ${reactor.powerOutput} power, $power is needed")
    val slots = modules.sumOf { it.requirements.slots ?: 0 }
    if (slots > frame.moduleSlots) gameError(4250, "The frame has ${frame.moduleSlots} module slots, $slots are needed")
    if (mounts.size > frame.mountingPoints) gameError(4251, "The frame has ${frame.mountingPoints} mounting points")
    if (cargo.units > cargo.capacity) gameError(4217, "The cargo of ship $symbol does not fit any more")
}

private enum class PartKind(
    val noShipyard: Int,
    val notInstalled: Int,
    val insufficientCredits: Int,
) {
    MOUNT(4246, 4247, 4248),
    MODULE(4266, 4267, 4268),
}

private fun Turn.modify(
    ship: Ship,
    part: String,
    kind: PartKind,
    change: (Ship) -> Ship,
): Serviced {
    requireShipyard(ship, kind.noShipyard)
    val changed = change(ship).let { it.copy(cargo = it.cargo.copy(capacity = capacityOf(it.modules))) }
    changed.requireBalance()
    val agent = pay(ship.owner, MODIFICATION_FEE, kind.insufficientCredits)
    return Serviced(save(changed), agent, ServiceTransaction(ship.nav.waypointSymbol, ship.symbol, part, MODIFICATION_FEE, now))
}

private fun notInstalled(
    ship: Ship,
    symbol: String,
    kind: PartKind,
): Nothing = gameError(kind.notInstalled, "Ship ${ship.symbol} has no $symbol")

fun Turn.installMount(
    ship: Ship,
    symbol: String,
): Serviced {
    val mount = Catalog.mounts[symbol] ?: invalidInput("Mount $symbol does not exist")
    return modify(ship, symbol, PartKind.MOUNT) { it.unload(symbol, 1).copy(mounts = it.mounts + mount) }
}

fun Turn.removeMount(
    ship: Ship,
    symbol: String,
): Serviced =
    modify(ship, symbol, PartKind.MOUNT) {
        val mount = it.mounts.firstOrNull { fitted -> fitted.symbol == symbol } ?: notInstalled(it, symbol, PartKind.MOUNT)
        it.load(symbol, 1).copy(mounts = it.mounts - mount)
    }

fun Turn.installModule(
    ship: Ship,
    symbol: String,
): Serviced {
    val module = Catalog.modules[symbol] ?: invalidInput("Module $symbol does not exist")
    return modify(ship, symbol, PartKind.MODULE) { it.unload(symbol, 1).copy(modules = it.modules + module) }
}

fun Turn.removeModule(
    ship: Ship,
    symbol: String,
): Serviced =
    modify(ship, symbol, PartKind.MODULE) {
        val module = it.modules.firstOrNull { fitted -> fitted.symbol == symbol } ?: notInstalled(it, symbol, PartKind.MODULE)
        it.load(symbol, 1).copy(modules = it.modules - module)
    }

private fun Ship.value() = componentValue(frame.symbol, reactor.symbol, engine.symbol, modules, mounts)

fun Turn.scrapPrice(ship: Ship): ServiceTransaction {
    requireShipyard(ship, 4263)
    val integrity = listOf(ship.frame.integrity, ship.reactor.integrity, ship.engine.integrity).average()
    val price = (ship.value() * SCRAP_SHARE * integrity).roundToInt()
    return ServiceTransaction(ship.nav.waypointSymbol, ship.symbol, totalPrice = price, timestamp = now)
}

fun Turn.scrap(ship: Ship): Pair<Agent, ServiceTransaction> {
    val transaction = scrapPrice(ship)
    remove(Kinds.ship, ship.symbol)
    earn(ship.owner, transaction.totalPrice)
    val record = agent(ship.owner)
    val updated = record.agent.copy(shipCount = record.agent.shipCount - 1)
    save(record.copy(agent = updated))
    return updated to transaction
}

fun Turn.repairPrice(ship: Ship): ServiceTransaction {
    requireShipyard(ship, 4264)
    val wear =
        listOf(
            1 - ship.frame.condition,
            1 - ship.reactor.condition,
            1 - ship.engine.condition,
        ).average()
    val price = (ship.value() * REPAIR_SHARE * wear).roundToInt().coerceAtLeast(0)
    return ServiceTransaction(ship.nav.waypointSymbol, ship.symbol, totalPrice = price, timestamp = now)
}

private fun afterRepair(
    condition: Double,
    integrity: Double,
) = if (condition < 1) (integrity - INTEGRITY_LOSS).coerceAtLeast(0.0) else integrity

fun Turn.repair(ship: Ship): Serviced {
    val transaction = repairPrice(ship)
    val agent = pay(ship.owner, transaction.totalPrice, 4265)
    val repaired =
        ship.copy(
            frame = ship.frame.copy(condition = 1.0, integrity = afterRepair(ship.frame.condition, ship.frame.integrity)),
            reactor = ship.reactor.copy(condition = 1.0, integrity = afterRepair(ship.reactor.condition, ship.reactor.integrity)),
            engine = ship.engine.copy(condition = 1.0, integrity = afterRepair(ship.engine.condition, ship.engine.integrity)),
        )
    return Serviced(save(repaired), agent, transaction)
}
