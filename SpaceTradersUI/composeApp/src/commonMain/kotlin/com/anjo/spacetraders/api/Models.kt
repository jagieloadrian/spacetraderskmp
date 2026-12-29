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
    val errorMessage: String,
    val httpStatusCode: Int,
    val gameErrorCode: Int? = null,
)
