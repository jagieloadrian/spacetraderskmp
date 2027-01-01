package com.anjo.spacetraders.api

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class ServerStatus(
    val status: String,
    val version: String,
    val resetDate: String,
    val serverResets: ServerResets,
)

@Serializable
data class ServerResets(
    val next: Instant,
    val frequency: String,
)

@Serializable
data class Agent(
    val symbol: String,
    val headquarters: String,
    val credits: Long,
    val startingFaction: String,
    val shipCount: Int,
)

@Serializable
data class ApiError(
    val message: String,
    val details: List<String> = emptyList(),
)

@Serializable
data class Page<T>(
    val data: List<T>,
    val meta: Meta,
)

@Serializable
data class Meta(
    val total: Int,
    val page: Int,
    val limit: Int,
)

@Serializable
data class Faction(
    val symbol: String,
    val name: String,
    val description: String,
    val isRecruiting: Boolean,
)

@Serializable
data class RegisterRequest(
    val symbol: String,
    val faction: String,
)

@Serializable
data class Contract(
    val id: String,
    val factionSymbol: String,
    val type: String,
    val terms: ContractTerms,
    val accepted: Boolean,
    val fulfilled: Boolean,
    val deadlineToAccept: Instant? = null,
)

@Serializable
data class ContractTerms(
    val deadline: Instant,
    val payment: ContractPayment,
    val deliver: List<Delivery> = emptyList(),
)

@Serializable
data class ContractPayment(
    val onAccepted: Long,
    val onFulfilled: Long,
)

@Serializable
data class Delivery(
    val tradeSymbol: String,
    val destinationSymbol: String,
    val unitsRequired: Int,
    val unitsFulfilled: Int,
) {
    val unitsLeft get() = unitsRequired - unitsFulfilled
}

@Serializable
data class ShipCargoRequest(
    val shipSymbol: String,
    val tradeSymbol: String,
    val units: Int,
)

@Serializable
data class Ship(
    val symbol: String,
    val registration: ShipRegistration,
    val nav: ShipNav,
    val cooldown: Cooldown,
    val modules: List<ShipPart>,
    val mounts: List<ShipPart>,
    val cargo: ShipCargo,
    val fuel: ShipFuel,
    val frame: ShipComponent = ShipComponent(),
    val reactor: ShipComponent = ShipComponent(),
    val engine: ShipComponent = ShipComponent(),
)

@Serializable
data class ShipComponent(
    val symbol: String = "",
    val name: String = "",
    val condition: Double = 1.0,
    val integrity: Double = 1.0,
)

@Serializable
data class ShipRegistration(
    val role: String,
)

@Serializable
data class ShipNav(
    val systemSymbol: String,
    val waypointSymbol: String,
    val route: ShipRoute,
    val status: String,
    val flightMode: String,
) {
    val isDocked get() = status == DOCKED
    val isInTransit get() = status == IN_TRANSIT

    companion object {
        const val DOCKED = "DOCKED"
        const val IN_ORBIT = "IN_ORBIT"
        const val IN_TRANSIT = "IN_TRANSIT"
    }
}

@Serializable
data class ShipRoute(
    val destination: RouteWaypoint,
    val arrival: Instant,
    val departureTime: Instant? = null,
    val origin: RouteWaypoint? = null,
) {
    fun progress(now: Instant): Float? {
        val length = departureTime?.let { arrival - it }?.takeIf { it.isPositive() } ?: return null
        return (1 - (arrival - now) / length).toFloat()
    }
}

@Serializable
data class RouteWaypoint(
    val symbol: String,
    val type: String,
    val x: Int,
    val y: Int,
)

@Serializable
data class Cooldown(
    val expiration: Instant? = null,
)

@Serializable
data class ShipPart(
    val symbol: String,
    val name: String,
)

@Serializable
data class ShipCargo(
    val capacity: Int,
    val units: Int,
    val inventory: List<CargoItem>,
) {
    fun unitsOf(symbol: String) = inventory.firstOrNull { it.symbol == symbol }?.units ?: 0
}

@Serializable
data class TradingPlace(
    val waypointSymbol: String,
    val x: Int,
    val y: Int,
    val sells: Set<String>,
    val buys: Set<String>,
)

@Serializable
data class CargoItem(
    val symbol: String,
    val name: String,
    val units: Int,
)

@Serializable
data class ShipFuel(
    val current: Int,
    val capacity: Int,
)

@Serializable
data class CargoRequest(
    val symbol: String,
    val units: Int,
)

@Serializable
data class PartRequest(
    val symbol: String,
)

@Serializable
data class DestinationRequest(
    val waypointSymbol: String,
)

@Serializable
data class FlightModeRequest(
    val flightMode: String,
)

@Serializable
data class RefineRequest(
    val produce: String,
)

@Serializable
data class PurchaseShipRequest(
    val shipType: String,
    val waypointSymbol: String,
)

@Serializable
data class Survey(
    val signature: String,
    val symbol: String,
    val deposits: List<Deposit>,
    val expiration: Instant,
    val size: String,
)

@Serializable
data class Deposit(
    val symbol: String,
)

@Serializable
data class SurveyResult(
    val surveys: List<Survey>,
)

@Serializable
data class ExtractRequest(
    val survey: Survey,
)

@Serializable
data class ExtractResult(
    val extraction: Extraction,
)

@Serializable
data class SiphonResult(
    val siphon: Extraction,
)

@Serializable
data class Extraction(
    val yield: CargoRequest,
)

@Serializable
data class TradeResult(
    val transaction: Transaction,
)

@Serializable
data class Transaction(
    val totalPrice: Long,
)

@Serializable
data class StarSystem(
    val symbol: String,
    val type: String,
    val x: Int,
    val y: Int,
    val waypoints: List<SystemWaypoint>,
)

@Serializable
data class SystemWaypoint(
    val symbol: String,
    val type: String,
    val x: Int,
    val y: Int,
    val orbits: String? = null,
)

@Serializable
data class Waypoint(
    val symbol: String,
    val type: String,
    val systemSymbol: String,
    val x: Int,
    val y: Int,
    val traits: List<Trait>,
    val isUnderConstruction: Boolean,
) {
    fun hasTrait(symbol: String) = traits.any { it.symbol == symbol }
}

@Serializable
data class Trait(
    val symbol: String,
    val name: String,
) {
    companion object {
        const val MARKETPLACE = "MARKETPLACE"
        const val SHIPYARD = "SHIPYARD"
    }
}

@Serializable
data class Market(
    val symbol: String,
    val exports: List<TradeGood>,
    val imports: List<TradeGood>,
    val exchange: List<TradeGood>,
    val tradeGoods: List<PricedGood> = emptyList(),
)

@Serializable
data class TradeGood(
    val symbol: String,
    val name: String,
)

@Serializable
data class PricedGood(
    val symbol: String,
    val type: String,
    val tradeVolume: Int,
    val supply: String,
    val purchasePrice: Long,
    val sellPrice: Long,
)

@Serializable
data class Shipyard(
    val symbol: String,
    val shipTypes: List<ShipTypeEntry>,
    val ships: List<ShipOffer> = emptyList(),
)

@Serializable
data class ShipTypeEntry(
    val type: String,
)

@Serializable
data class ShipOffer(
    val type: String,
    val name: String,
    val description: String,
    val purchasePrice: Long,
)

@Serializable
data class JumpGate(
    val connections: List<String>,
)

@Serializable
data class Construction(
    val materials: List<ConstructionMaterial>,
    val isComplete: Boolean,
)

@Serializable
data class ConstructionMaterial(
    val tradeSymbol: String,
    val required: Int,
    val fulfilled: Int,
)

fun systemOf(waypointSymbol: String) = waypointSymbol.substringBeforeLast('-')

@Serializable
data class Bot(
    val shipSymbol: String,
    val task: String,
    val active: Boolean,
    val status: String,
    val updatedAt: Instant,
)

@Serializable
data class BotRequest(
    val task: String,
)

@Serializable
data class RegistrationSettings(
    val enabled: Boolean,
    val symbol: String? = null,
)

@Serializable
data class AccountTokenState(
    val configured: Boolean,
    val editable: Boolean,
)

@Serializable
class AccountTokenRequest(
    val token: String,
)

object FlightMode {
    const val DRIFT = "DRIFT"
    const val STEALTH = "STEALTH"
    const val CRUISE = "CRUISE"
    const val BURN = "BURN"

    val all = listOf(DRIFT, STEALTH, CRUISE, BURN)
}

object BotTask {
    const val CONTRACTS = "CONTRACTS"
    const val MINING = "MINING"
    const val SIPHONING = "SIPHONING"
    const val REFINING = "REFINING"
    const val TRADING = "TRADING"
    const val JUMP_TRADING = "JUMP_TRADING"
}
