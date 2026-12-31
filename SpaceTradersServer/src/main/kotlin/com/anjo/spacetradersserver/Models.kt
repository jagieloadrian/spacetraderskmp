package com.anjo.spacetradersserver

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class Meta(
    val total: Int,
    val page: Int,
    val limit: Int,
)

@Serializable
data class Agent(
    val symbol: String,
    val headquarters: String,
    val credits: Long,
    val startingFaction: String,
    val shipCount: Int,
    val accountId: String = "local",
)

@Serializable
data class Trait(
    val symbol: String,
    val name: String,
    val description: String,
)

@Serializable
data class Faction(
    val symbol: String,
    val name: String,
    val description: String,
    val headquarters: String?,
    val traits: List<Trait>,
    val isRecruiting: Boolean,
)

@Serializable
data class ContractPayment(
    val onAccepted: Int,
    val onFulfilled: Int,
)

@Serializable
data class ContractDelivery(
    val tradeSymbol: String,
    val destinationSymbol: String,
    val unitsRequired: Int,
    val unitsFulfilled: Int = 0,
)

@Serializable
data class ContractTerms(
    val deadline: Instant,
    val payment: ContractPayment,
    val deliver: List<ContractDelivery>,
)

@Serializable
data class Contract(
    val id: String,
    val factionSymbol: String,
    val type: String,
    val terms: ContractTerms,
    val accepted: Boolean,
    val fulfilled: Boolean,
    val expiration: Instant,
    val deadlineToAccept: Instant,
)

@Serializable
data class Symbol(
    val symbol: String,
)

@Serializable
data class SystemWaypoint(
    val symbol: String,
    val type: String,
    val x: Int,
    val y: Int,
    val orbitals: List<Symbol>,
    val orbits: String? = null,
)

@Serializable
data class StarSystem(
    val symbol: String,
    val sectorSymbol: String,
    val type: String,
    val x: Int,
    val y: Int,
    val waypoints: List<SystemWaypoint>,
    val factions: List<Symbol>,
    val constellation: String = "",
    val name: String = "",
)

@Serializable
data class Chart(
    val waypointSymbol: String,
    val submittedBy: String,
    val submittedOn: Instant,
)

@Serializable
data class Waypoint(
    val symbol: String,
    val type: String,
    val systemSymbol: String,
    val x: Int,
    val y: Int,
    val orbitals: List<Symbol>,
    val orbits: String? = null,
    val faction: Symbol? = null,
    val traits: List<Trait>,
    val modifiers: List<Trait> = emptyList(),
    val chart: Chart? = null,
    val isUnderConstruction: Boolean = false,
) {
    fun has(trait: String) = traits.any { it.symbol == trait }
}

@Serializable
data class RouteWaypoint(
    val symbol: String,
    val type: String,
    val systemSymbol: String,
    val x: Int,
    val y: Int,
)

@Serializable
data class Route(
    val destination: RouteWaypoint,
    val origin: RouteWaypoint,
    val departureTime: Instant,
    val arrival: Instant,
    val departure: RouteWaypoint = origin,
)

@Serializable
data class Nav(
    val systemSymbol: String,
    val waypointSymbol: String,
    val route: Route,
    val status: String,
    val flightMode: String,
)

@Serializable
data class Registration(
    val name: String,
    val factionSymbol: String,
    val role: String,
)

@Serializable
data class Crew(
    val current: Int,
    val required: Int,
    val capacity: Int,
    val rotation: String = "STRICT",
    val morale: Int = 100,
    val wages: Int = 0,
)

@Serializable
data class ConditionEvent(
    val symbol: String,
    val component: String,
    val name: String,
    val description: String,
)

@Serializable
data class Requirements(
    val power: Int,
    val crew: Int,
    val slots: Int? = null,
)

@Serializable
data class Frame(
    val symbol: String,
    val name: String,
    val description: String,
    val condition: Double = 1.0,
    val integrity: Double = 1.0,
    val moduleSlots: Int,
    val mountingPoints: Int,
    val fuelCapacity: Int,
    val requirements: Requirements,
    val quality: Int = 1,
)

@Serializable
data class Reactor(
    val symbol: String,
    val name: String,
    val description: String,
    val condition: Double = 1.0,
    val integrity: Double = 1.0,
    val powerOutput: Int,
    val requirements: Requirements,
    val quality: Int = 1,
)

@Serializable
data class Engine(
    val symbol: String,
    val name: String,
    val description: String,
    val condition: Double = 1.0,
    val integrity: Double = 1.0,
    val speed: Int,
    val requirements: Requirements,
    val quality: Int = 1,
)

@Serializable
data class Cooldown(
    val shipSymbol: String,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val expiration: Instant? = null,
)

@Serializable
data class Module(
    val symbol: String,
    val name: String,
    val description: String,
    val capacity: Int? = null,
    val range: Int? = null,
    val requirements: Requirements,
)

@Serializable
data class Mount(
    val symbol: String,
    val name: String,
    val description: String,
    val strength: Int,
    val deposits: List<String>? = null,
    val requirements: Requirements,
)

@Serializable
data class CargoItem(
    val symbol: String,
    val name: String,
    val description: String,
    val units: Int,
)

@Serializable
data class Cargo(
    val capacity: Int,
    val units: Int = 0,
    val inventory: List<CargoItem> = emptyList(),
)

@Serializable
data class FuelConsumed(
    val amount: Int,
    val timestamp: Instant,
)

@Serializable
data class Fuel(
    val current: Int,
    val capacity: Int,
    val consumed: FuelConsumed? = null,
)

@Serializable
data class Ship(
    val symbol: String,
    val registration: Registration,
    val nav: Nav,
    val crew: Crew,
    val frame: Frame,
    val reactor: Reactor,
    val engine: Engine,
    val cooldown: Cooldown,
    val modules: List<Module>,
    val mounts: List<Mount>,
    val cargo: Cargo,
    val fuel: Fuel,
)

@Serializable
data class MarketTransaction(
    val waypointSymbol: String,
    val shipSymbol: String,
    val tradeSymbol: String,
    val type: String,
    val units: Int,
    val pricePerUnit: Int,
    val totalPrice: Int,
    val timestamp: Instant,
)

@Serializable
data class MarketTradeGood(
    val symbol: String,
    val type: String,
    val tradeVolume: Int,
    val supply: String,
    val activity: String? = null,
    val purchasePrice: Int,
    val sellPrice: Int,
)

@Serializable
data class Market(
    val symbol: String,
    val exports: List<Trait>,
    val imports: List<Trait>,
    val exchange: List<Trait>,
    val transactions: List<MarketTransaction>? = null,
    val tradeGoods: List<MarketTradeGood>? = null,
)

@Serializable
data class ShipTypeReference(
    val type: String,
)

@Serializable
data class ShipyardCrew(
    val required: Int,
    val capacity: Int,
)

@Serializable
data class ShipyardShip(
    val type: String,
    val name: String,
    val description: String,
    val supply: String,
    val purchasePrice: Int,
    val frame: Frame,
    val reactor: Reactor,
    val engine: Engine,
    val modules: List<Module>,
    val mounts: List<Mount>,
    val crew: ShipyardCrew,
    val symbol: String = type,
)

@Serializable
data class ShipyardTransaction(
    val waypointSymbol: String,
    val shipSymbol: String,
    val shipType: String,
    val price: Int,
    val agentSymbol: String,
    val timestamp: Instant,
)

@Serializable
data class Shipyard(
    val symbol: String,
    val shipTypes: List<ShipTypeReference>,
    val transactions: List<ShipyardTransaction>? = null,
    val ships: List<ShipyardShip>? = null,
    val modificationsFee: Int,
)

@Serializable
data class JumpGate(
    val symbol: String,
    val connections: List<String>,
)

@Serializable
data class ConstructionMaterial(
    val tradeSymbol: String,
    val required: Int,
    val fulfilled: Int = 0,
)

@Serializable
data class Construction(
    val symbol: String,
    val materials: List<ConstructionMaterial>,
    val isComplete: Boolean,
)

@Serializable
data class Survey(
    val signature: String,
    val symbol: String,
    val deposits: List<Symbol>,
    val expiration: Instant,
    val size: String,
)

@Serializable
data class Yield(
    val symbol: String,
    val units: Int,
)

@Serializable
data class Extraction(
    val shipSymbol: String,
    val `yield`: Yield,
)

@Serializable
data class TradeUnits(
    val tradeSymbol: String,
    val units: Int,
)

@Serializable
data class ScannedSystem(
    val symbol: String,
    val sectorSymbol: String,
    val type: String,
    val x: Int,
    val y: Int,
    val distance: Int,
)

@Serializable
data class ScannedShip(
    val symbol: String,
    val registration: Registration,
    val nav: Nav,
    val frame: Symbol,
    val reactor: Symbol,
    val engine: Symbol,
    val mounts: List<Symbol>,
)

@Serializable
data class ServiceTransaction(
    val waypointSymbol: String,
    val shipSymbol: String,
    val tradeSymbol: String? = null,
    val totalPrice: Int,
    val timestamp: Instant,
)
