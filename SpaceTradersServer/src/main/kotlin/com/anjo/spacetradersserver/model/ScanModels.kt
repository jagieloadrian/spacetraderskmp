package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable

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
