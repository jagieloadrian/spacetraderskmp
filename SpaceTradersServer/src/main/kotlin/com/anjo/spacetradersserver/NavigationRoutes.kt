package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.NavStatus
import io.ktor.server.routing.Route
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable

@Serializable
private data class Destination(
    val waypointSymbol: String,
)

@Serializable
private data class FlightModeChange(
    val flightMode: String? = null,
)

@Serializable
internal data class RefuelRequest(
    val units: Int? = null,
    val fromCargo: Boolean = false,
)

fun Route.navigationRoutes(world: World) {
    route(SHIP) {
        post("/orbit") { withShip(world) { fields("nav" to json(moor(it, NavStatus.IN_ORBIT).nav)) } }
        post("/dock") { withShip(world) { fields("nav" to json(moor(it, NavStatus.DOCKED).nav)) } }
        post("/navigate") {
            val request = body<Destination>()
            withShip(world) { ship ->
                navigate(ship, request.waypointSymbol).let {
                    fields("fuel" to json(it.ship.fuel), "nav" to json(it.ship.nav), "events" to json(it.events))
                }
            }
        }
        post("/warp") {
            val request = body<Destination>()
            withShip(world) { ship ->
                warp(ship, request.waypointSymbol).let {
                    fields(
                        "fuel" to json(it.ship.fuel),
                        "nav" to json(it.ship.nav),
                    )
                }
            }
        }
        post("/jump") {
            val request = body<Destination>()
            withShip(world) { ship ->
                val jump = jump(ship, request.waypointSymbol)
                fields(
                    "nav" to json(jump.ship.nav),
                    "cooldown" to json(jump.ship.cooldown),
                    "transaction" to json(jump.transaction),
                    "agent" to json(jump.agent),
                )
            }
        }
        patch("/nav") {
            val request = body<FlightModeChange>()
            withShip(world) { ship ->
                setFlightMode(
                    ship,
                    request.flightMode,
                ).let { fields("nav" to json(it.nav), "fuel" to json(it.fuel), "events" to NOTHING) }
            }
        }
        post("/refuel") {
            val request = body<RefuelRequest>()
            withShip(world) { ship ->
                val refuelled = refuel(ship, request.units, request.fromCargo)
                fields(
                    "agent" to json(refuelled.agent),
                    "fuel" to json(refuelled.ship.fuel),
                    "cargo" to json(refuelled.ship.cargo),
                    "transaction" to json(refuelled.transaction),
                )
            }
        }
    }
}
