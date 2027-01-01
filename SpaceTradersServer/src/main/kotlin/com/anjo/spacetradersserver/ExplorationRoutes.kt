package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.explorationRoutes(world: World) {
    route(SHIP) {
        post("/chart") {
            withShip(world, HttpStatusCode.Created) { ship ->
                chart(ship).let { fields("chart" to json(it.chart), "waypoint" to json(it.waypoint), "agent" to json(it.agent)) }
            }
        }
        post("/scan/systems") {
            withShip(world, HttpStatusCode.Created) { ship ->
                fields(
                    "cooldown" to json(scan(ship).cooldown),
                    "systems" to json(nearbySystems(ship)),
                )
            }
        }
        post("/scan/waypoints") {
            withShip(world, HttpStatusCode.Created) { ship ->
                fields("cooldown" to json(scan(ship).cooldown), "waypoints" to json(waypointsOf(ship.nav.systemSymbol)))
            }
        }
        post("/scan/ships") {
            withShip(
                world,
                HttpStatusCode.Created,
            ) { ship -> fields("cooldown" to json(scan(ship).cooldown), "ships" to json(nearbyShips(ship))) }
        }
    }
}
