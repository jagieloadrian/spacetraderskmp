package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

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
