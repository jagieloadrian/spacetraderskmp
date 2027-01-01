package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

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
data class ServiceTransaction(
    val waypointSymbol: String,
    val shipSymbol: String,
    val tradeSymbol: String? = null,
    val totalPrice: Int,
    val timestamp: Instant,
)
