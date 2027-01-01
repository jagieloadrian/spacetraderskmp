package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable

internal const val SHIP = "/my/ships/{ship}"

@Serializable
private data class ShipRequest(
    val shipType: String,
    val waypointSymbol: String,
)

fun Route.fleetRoutes(world: World) {
    route("/my") {
        get("/ships") { respondPage(asAgent(world) { fleet(it) }) }
        post("/ships") {
            val request = body<ShipRequest>()
            val bought = asAgent(world) { purchaseShip(it, request.shipType, request.waypointSymbol) }
            respondData(
                fields("agent" to json(bought.agent), "ship" to json(bought.ship), "transaction" to json(bought.transaction)),
                HttpStatusCode.Created,
            )
        }
    }

    route(SHIP) {
        get { withShip(world) { json(it) } }
        get("/cargo") { withShip(world) { json(it.cargo) } }
        get("/nav") { withShip(world) { json(it.nav) } }
        get("/mounts") { withShip(world) { json(it.mounts) } }
        get("/modules") { withShip(world) { json(it.modules) } }
        get("/cooldown") {
            val cooldown = asAgent(world) { ship(it, path("ship")).cooldown }
            if (cooldown.remainingSeconds > 0) respondData(json(cooldown)) else call.respond(HttpStatusCode.NoContent)
        }
    }
}
