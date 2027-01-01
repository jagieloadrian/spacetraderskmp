package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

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
