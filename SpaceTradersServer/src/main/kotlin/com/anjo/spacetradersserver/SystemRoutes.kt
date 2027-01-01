package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.path
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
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
        get { respondData(asGuest(world) { json(waypoint(waypointPath()).asSeen()) }) }
        get("/market") { respondData(asGuest(world) { json(market(waypointPath(), it)) }) }
        get("/shipyard") { respondData(asGuest(world) { json(shipyard(waypointPath(), it)) }) }
        get("/jump-gate") {
            respondData(
                asGuest(world) {
                    json(find(Kinds.gate, waypointPath()) ?: notFound("Jump gate ${waypointPath()}"))
                },
            )
        }
        get("/construction") { respondData(asGuest(world) { json(construction(waypointPath())) }) }
        post("/construction/supply") {
            val request = body<DeliveryRequest>()
            respondData(
                asGuest(world) {
                    val owner = it ?: authenticate(null)
                    val (construction, ship) =
                        supplyConstruction(
                            owner,
                            waypointPath(),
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

private fun RoutingContext.waypointPath(): String {
    val symbol = path("waypoint")
    if (symbol.substringBeforeLast('-') != path("system")) notFound("Waypoint $symbol in ${path("system")}")
    return symbol
}
