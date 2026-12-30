package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import kotlin.math.roundToInt

private const val MODIFICATION_FEE = 1000
private const val SHIP_MARKUP = 1.1
private const val SCRAP_SHARE = 0.4
private const val REPAIR_SHARE = 0.2
private const val KEPT_TRANSACTIONS = 20

private fun Turn.shipyardAt(symbol: String): ShipyardRecord {
    waypoint(symbol)
    return find(Kinds.shipyard, symbol) ?: gameError(4246, "Waypoint $symbol has no shipyard", HttpStatusCode.NotFound)
}

private fun Turn.isPresent(
    owner: String,
    waypoint: String,
) = fleet(owner).any { it.nav.waypointSymbol == waypoint && it.nav.status != "IN_TRANSIT" }

private fun shipPrice(model: ShipModel) = (model.value * SHIP_MARKUP).roundToInt()

fun Turn.shipyard(
    symbol: String,
    viewer: String?,
): Shipyard {
    val record = shipyardAt(symbol)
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
    val record = shipyardAt(at)
    if (type !in record.types) gameError(4247, "The shipyard at $at does not sell $type")
    if (!isPresent(owner, at)) gameError(4248, "One of your ships must be at $at")
    val price = shipPrice(Catalog.ships.getValue(type))
    pay(owner, price, 4216)
    val ship = buildShip(owner, type, at, "DOCKED")
    val transaction = ShipyardTransaction(at, ship.symbol, type, price, owner, now)
    put(Kinds.shipyard, at, record.copy(transactions = (listOf(transaction) + record.transactions).take(KEPT_TRANSACTIONS)))
    return BoughtShip(agent(owner).agent, ship, transaction)
}

data class Serviced(
    val ship: Ship,
    val agent: Agent,
    val transaction: ServiceTransaction,
)

private fun Turn.requireShipyard(ship: Ship) {
    ship.requireDocked()
    shipyardAt(ship.nav.waypointSymbol)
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

private fun Turn.modify(
    ship: Ship,
    part: String,
    change: (Ship) -> Ship,
): Serviced {
    requireShipyard(ship)
    val changed = change(ship).let { it.copy(cargo = it.cargo.copy(capacity = capacityOf(it.modules))) }
    changed.requireBalance()
    val agent = pay(ship.owner, MODIFICATION_FEE)
    return Serviced(save(changed), agent, ServiceTransaction(ship.nav.waypointSymbol, ship.symbol, part, MODIFICATION_FEE, now))
}

fun Turn.installMount(
    ship: Ship,
    symbol: String,
): Serviced {
    val mount = Catalog.mounts[symbol] ?: gameError(422, "Mount $symbol does not exist", UNPROCESSABLE)
    return modify(ship, symbol) { it.unload(symbol, 1).copy(mounts = it.mounts + mount) }
}

fun Turn.removeMount(
    ship: Ship,
    symbol: String,
): Serviced {
    val mount = ship.mounts.firstOrNull { it.symbol == symbol } ?: gameError(4227, "Ship ${ship.symbol} has no $symbol")
    return modify(ship, symbol) { it.load(symbol, 1).copy(mounts = it.mounts - mount) }
}

fun Turn.installModule(
    ship: Ship,
    symbol: String,
): Serviced {
    val module = Catalog.modules[symbol] ?: gameError(422, "Module $symbol does not exist", UNPROCESSABLE)
    return modify(ship, symbol) { it.unload(symbol, 1).copy(modules = it.modules + module) }
}

fun Turn.removeModule(
    ship: Ship,
    symbol: String,
): Serviced {
    val module = ship.modules.firstOrNull { it.symbol == symbol } ?: gameError(4227, "Ship ${ship.symbol} has no $symbol")
    return modify(ship, symbol) { it.load(symbol, 1).copy(modules = it.modules - module) }
}

private fun Ship.value() = componentValue(frame.symbol, reactor.symbol, engine.symbol, modules, mounts)

fun Turn.scrapPrice(ship: Ship): ServiceTransaction {
    requireShipyard(ship)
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
    requireShipyard(ship)
    val wear =
        listOf(
            ship.frame.integrity - ship.frame.condition,
            ship.reactor.integrity - ship.reactor.condition,
            ship.engine.integrity - ship.engine.condition,
        ).average()
    val price = (ship.value() * REPAIR_SHARE * wear).roundToInt().coerceAtLeast(0)
    return ServiceTransaction(ship.nav.waypointSymbol, ship.symbol, totalPrice = price, timestamp = now)
}

fun Turn.repair(ship: Ship): Serviced {
    val transaction = repairPrice(ship)
    val agent = pay(ship.owner, transaction.totalPrice)
    val repaired =
        ship.copy(
            frame = ship.frame.copy(condition = ship.frame.integrity),
            reactor = ship.reactor.copy(condition = ship.reactor.integrity),
            engine = ship.engine.copy(condition = ship.engine.integrity),
        )
    return Serviced(save(repaired), agent, transaction)
}
