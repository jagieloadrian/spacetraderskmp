package com.anjo.spacetradersservice.model.dto

data class TradingPlace(
    val waypointSymbol: String,
    val x: Int,
    val y: Int,
    val sells: Set<String>,
    val buys: Set<String>,
)
