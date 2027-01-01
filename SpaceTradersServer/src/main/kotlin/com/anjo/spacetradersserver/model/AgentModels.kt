package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable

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
