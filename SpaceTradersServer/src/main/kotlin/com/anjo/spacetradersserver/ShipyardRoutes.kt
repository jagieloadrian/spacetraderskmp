package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Ship
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.request.path
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
private data class PartRequest(
    val symbol: String,
)

fun Route.shipyardRoutes(world: World) {
    fun serviced(
        result: Serviced,
        parts: Pair<String, JsonElement>,
    ) = fields("agent" to json(result.agent), parts, "cargo" to json(result.ship.cargo), "transaction" to json(result.transaction))

    route(SHIP) {
        fun part(
            path: String,
            name: String,
            parts: (Ship) -> JsonElement,
            action: Turn.(Ship, String) -> Serviced,
        ) = post(path) {
            val request = body<PartRequest>()
            withShip(world, HttpStatusCode.Created) { ship -> action(ship, request.symbol).let { serviced(it, name to parts(it.ship)) } }
        }
        part("/mounts/install", "mounts", { json(it.mounts) }) { ship, symbol -> installMount(ship, symbol) }
        part("/mounts/remove", "mounts", { json(it.mounts) }) { ship, symbol -> removeMount(ship, symbol) }
        part("/modules/install", "modules", { json(it.modules) }) { ship, symbol -> installModule(ship, symbol) }
        part("/modules/remove", "modules", { json(it.modules) }) { ship, symbol -> removeModule(ship, symbol) }
        get("/scrap") { withShip(world) { fields("transaction" to json(scrapPrice(it))) } }
        post("/scrap") {
            withShip(world) { ship ->
                scrap(ship).let { (agent, transaction) -> fields("agent" to json(agent), "transaction" to json(transaction)) }
            }
        }
        get("/repair") { withShip(world) { fields("transaction" to json(repairPrice(it))) } }
        post("/repair") {
            withShip(world) { ship ->
                repair(ship).let { fields("agent" to json(it.agent), "ship" to json(it.ship), "transaction" to json(it.transaction)) }
            }
        }
    }
}
