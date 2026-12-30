package com.anjo.spacetradersserver

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

data class FlightModeRule(
    val timeMultiplier: Double,
    val fuelPerDistance: Double,
)

data class Settings(
    val seed: Long,
    val accountToken: String,
    val adminToken: String = "",
    val systems: Int = 50,
    val timeScale: Double = 1.0,
    val resetInterval: Duration = 7.days,
    val startingCredits: Long = 175_000,
    val flightModes: Map<String, FlightModeRule> =
        mapOf(
            "CRUISE" to FlightModeRule(25.0, 1.0),
            "DRIFT" to FlightModeRule(250.0, 0.0),
            "BURN" to FlightModeRule(12.5, 2.0),
            "STEALTH" to FlightModeRule(30.0, 1.0),
        ),
)
