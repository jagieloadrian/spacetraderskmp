package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.path
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable

@Serializable
internal data class DeliveryRequest(
    val shipSymbol: String,
    val tradeSymbol: String,
    val units: Int,
)

fun Route.contractRoutes(world: World) {
    route("/my") {
        get("/contracts") { respondPage(asAgent(world) { contracts(it) }) }
        get("/contracts/{id}") { respondData(asAgent(world) { json(contract(it, path("id"))) }) }
        post("/contracts/{id}/accept") {
            respondData(
                asAgent(world) {
                    accept(it, path("id")).let { (agent, contract) ->
                        fields(
                            "agent" to json(agent),
                            "contract" to json(contract),
                        )
                    }
                },
            )
        }
        post("/contracts/{id}/deliver") {
            val request = body<DeliveryRequest>()
            respondData(
                asAgent(world) {
                    val (contract, ship) = deliver(it, path("id"), request.shipSymbol, request.tradeSymbol, request.units)
                    fields("contract" to json(contract), "cargo" to json(ship.cargo))
                },
            )
        }
        post("/contracts/{id}/fulfill") {
            respondData(
                asAgent(world) {
                    fulfill(it, path("id")).let { (agent, contract) ->
                        fields(
                            "agent" to json(agent),
                            "contract" to json(contract),
                        )
                    }
                },
            )
        }
    }

    post("$SHIP/negotiate/contract") { withShip(world, HttpStatusCode.Created) { fields("contract" to json(negotiate(it))) } }
}
