package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Contract
import com.anjo.spacetradersserver.model.ContractDelivery
import com.anjo.spacetradersserver.model.ContractPayment
import com.anjo.spacetradersserver.model.ContractTerms
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.Symbol
import com.anjo.spacetradersserver.model.TradeType
import io.ktor.http.HttpStatusCode
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days

private const val ADVANCE_SHARE = 0.16
private const val BASE_REWARD = 4000
private const val MARKUP = 1.2
private val CONTRACT_VALUE = 9_000..45_000
private val MINED_GOODS = listOf("IRON_ORE", "COPPER_ORE", "ALUMINUM_ORE")

private fun Turn.isOpen(contract: Contract) =
    !contract.fulfilled && (if (contract.accepted) contract.terms.deadline else contract.deadlineToAccept) > now

fun Turn.contracts(owner: String): List<Contract> =
    all(Kinds.contract)
        .values
        .filter {
            it.owner == owner
        }.map { it.contract }
        .sortedBy { it.expiration }

fun Turn.contract(
    owner: String,
    id: String,
): Contract = find(Kinds.contract, id)?.takeIf { it.owner == owner }?.contract ?: notFound("Contract $id")

private fun Turn.save(
    owner: String,
    contract: Contract,
) = contract.also { put(Kinds.contract, it.id, ContractRecord(owner, it)) }

fun Turn.negotiate(ship: Ship): Contract {
    ship.requireArrived()
    if (waypoint(ship.nav.waypointSymbol).faction == null) gameError(4700, "No faction offers contracts at ${ship.nav.waypointSymbol}")
    return offerContract(ship.owner, ship)
}

fun Turn.offerContract(
    owner: String,
    ship: Ship,
): Contract {
    contracts(owner).firstOrNull(::isOpen)?.let { gameError(4511, "Agent $owner already has the contract ${it.id}") }
    val goods =
        system(ship.nav.systemSymbol)
            .waypoints
            .mapNotNull { waypoint -> find(Kinds.market, waypoint.symbol)?.let { waypoint.symbol to it.goods } }
    val exported = goods.flatMap { (_, offers) -> offers.filter { it.type == TradeType.EXPORT }.map { it.symbol } }
    val wanted =
        if (contracts(owner).isEmpty() || random.nextBoolean() ||
            exported.isEmpty()
        ) {
            MINED_GOODS.random(random)
        } else {
            exported.random(random)
        }
    val markets = goods.filter { (_, offers) -> offers.size > 2 && offers.none { it.symbol == wanted && it.type == TradeType.EXPORT } }
    val buyers = markets.filter { (_, offers) -> offers.any { it.symbol == wanted } }.ifEmpty { markets }
    val destination = buyers.randomOrNull(random)?.first ?: gameError(4700, "No market in this system needs a delivery")
    val units = (CONTRACT_VALUE.random(random) / Catalog.price(wanted)).coerceIn(5, 120)
    val reward = BASE_REWARD + (units * Catalog.price(wanted) * MARKUP).roundToInt()
    val advance = (reward * ADVANCE_SHARE).roundToInt()
    val terms =
        ContractTerms(
            now + 7.days,
            ContractPayment(advance, reward - advance),
            listOf(ContractDelivery(wanted, destination, units)),
        )
    val id = "contract-${random.nextLong().toULong().toString(36)}"
    val faction = checkNotNull(waypoint(ship.nav.waypointSymbol).faction ?: Symbol(agent(owner).agent.startingFaction))
    return save(owner, Contract(id, faction.symbol, "PROCUREMENT", terms, accepted = false, fulfilled = false, now + 1.days, now + 1.days))
}

fun Turn.accept(
    owner: String,
    id: String,
): Pair<Agent, Contract> {
    val contract = contract(owner, id)
    if (contract.accepted) gameError(4501, "Contract $id is already accepted", HttpStatusCode.Conflict)
    if (contract.deadlineToAccept <= now) gameError(4503, "The offer of contract $id has expired")
    return earn(owner, contract.terms.payment.onAccepted) to save(owner, contract.copy(accepted = true))
}

private fun Turn.activeContract(
    owner: String,
    id: String,
): Contract {
    val contract = contract(owner, id)
    if (contract.fulfilled) gameError(4504, "Contract $id is already fulfilled", HttpStatusCode.Conflict)
    if (!contract.accepted) gameError(4505, "Contract $id is not accepted")
    if (contract.terms.deadline <= now) gameError(4503, "The deadline of contract $id has passed")
    return contract
}

fun Turn.deliver(
    owner: String,
    id: String,
    shipSymbol: String,
    good: String,
    units: Int,
): Pair<Contract, Ship> {
    val contract = activeContract(owner, id)
    val ship = ship(owner, shipSymbol)
    ship.requireDocked()
    val delivery = contract.terms.deliver.firstOrNull { it.tradeSymbol == good } ?: gameError(4508, "Contract $id does not need $good")
    if (delivery.destinationSymbol !=
        ship.nav.waypointSymbol
    ) {
        gameError(4510, "The goods must be delivered to ${delivery.destinationSymbol}")
    }
    val missing = delivery.unitsRequired - delivery.unitsFulfilled
    if (units > missing) gameError(4509, "Contract $id needs only $missing more $good")
    val unloaded = save(ship.unload(good, units))
    val deliveries = contract.terms.deliver.map { if (it == delivery) it.copy(unitsFulfilled = it.unitsFulfilled + units) else it }
    return save(owner, contract.copy(terms = contract.terms.copy(deliver = deliveries))) to unloaded
}

fun Turn.fulfill(
    owner: String,
    id: String,
): Pair<Agent, Contract> {
    val contract = activeContract(owner, id)
    if (contract.terms.deliver.any { it.unitsFulfilled < it.unitsRequired }) gameError(4502, "Contract $id still needs deliveries")
    return earn(owner, contract.terms.payment.onFulfilled) to save(owner, contract.copy(fulfilled = true))
}
