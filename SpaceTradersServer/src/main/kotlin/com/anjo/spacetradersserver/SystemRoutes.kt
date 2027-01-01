package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.path
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.systemRoutes(world: World) {
    get("/market/supply-chain") { respondData(fields("exportToImportMap" to json(Catalog.supplyChain))) }
    get("/systems") { respondPage(asGuest(world) { all(Kinds.system).values.sortedBy { it.symbol } }) }
    route("/systems/{system}") {
        get { respondData(asGuest(world) { json(system(path("system"))) }) }
        get("/waypoints") {
            val parameters = call.request.queryParameters
            val filter = WaypointFilter(parameters["type"], parameters.getAll("traits").orEmpty())
            respondPage(asGuest(world) { waypointsOf(path("system")).filter(filter::matches) })
        }
    }
    route("/systems/{system}/waypoints/{waypoint}") {
        get { respondData(asGuest(world) { json(waypoint(path("waypoint")).asSeen()) }) }
        get("/market") { respondData(asGuest(world) { json(market(path("waypoint"), it)) }) }
        get("/shipyard") { respondData(asGuest(world) { json(shipyard(path("waypoint"), it)) }) }
        get("/jump-gate") {
            respondData(
                asGuest(world) {
                    json(find(Kinds.gate, path("waypoint")) ?: notFound("Jump gate ${path("waypoint")}"))
                },
            )
        }
        get("/construction") { respondData(asGuest(world) { json(construction(path("waypoint"))) }) }
        post("/construction/supply") {
            val request = body<DeliveryRequest>()
            respondData(
                asGuest(world) {
                    val owner = it ?: authenticate(null)
                    val (construction, ship) =
                        supplyConstruction(
                            owner,
                            path("waypoint"),
                            request.shipSymbol,
                            request.tradeSymbol,
                            request.units,
                        )
                    fields("construction" to json(construction), "cargo" to json(ship.cargo))
                },
                HttpStatusCode.Created,
            )
        }
    }
}
