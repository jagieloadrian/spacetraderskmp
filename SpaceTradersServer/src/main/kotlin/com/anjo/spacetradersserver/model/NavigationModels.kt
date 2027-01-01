package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

enum class NavStatus { IN_TRANSIT, IN_ORBIT, DOCKED }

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
    val status: NavStatus,
    val flightMode: String,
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
