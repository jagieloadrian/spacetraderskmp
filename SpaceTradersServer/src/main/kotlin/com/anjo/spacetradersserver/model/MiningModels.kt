package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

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
