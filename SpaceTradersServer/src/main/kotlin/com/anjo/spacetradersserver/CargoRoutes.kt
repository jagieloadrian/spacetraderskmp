package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable

@Serializable
internal data class CargoRequest(
    val symbol: String,
    val units: Int,
)

fun Route.cargoRoutes(world: World) {
    fun traded(trade: Trade) =
        fields(
            "agent" to json(trade.agent),
            "cargo" to json(trade.ship.cargo),
            "transaction" to json(trade.transaction),
        )

    route(SHIP) {
        post("/purchase") {
            val request = body<CargoRequest>()
            withShip(world, HttpStatusCode.Created) { traded(purchase(it, request.symbol, request.units)) }
        }
        post("/sell") {
            val request = body<CargoRequest>()
            withShip(world, HttpStatusCode.Created) { traded(sell(it, request.symbol, request.units)) }
        }
        post("/jettison") {
            val request = body<CargoRequest>()
            withShip(world) { ship ->
                fields("cargo" to json(jettison(ship, request.symbol, request.units).cargo))
            }
        }
        post("/transfer") {
            val request = body<DeliveryRequest>()
            withShip(world) { fields("cargo" to json(transfer(it, request.shipSymbol, request.tradeSymbol, request.units).cargo)) }
        }
    }
}
