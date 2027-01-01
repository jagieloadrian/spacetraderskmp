package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.path
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

fun Route.agentRoutes(world: World) {
    post("/register") {
        val request = body<RegisterRequest>()
        val token = bearer()
        val registered = world.play { register(request, token) }
        respondData(
            fields(
                "agent" to json(registered.agent),
                "contract" to json(registered.contract),
                "faction" to json(registered.faction),
                "ship" to json(registered.ships.first()),
                "ships" to json(registered.ships),
                "token" to json(registered.token),
            ),
            HttpStatusCode.Created,
        )
    }
    get("/agents") { respondPage(asGuest(world) { all(Kinds.agent).values.map { it.agent }.sortedBy { it.symbol } }) }
    get("/agents/{agent}") { respondData(asGuest(world) { json(agent(path("agent")).agent) }) }

    get("/my/agent") { respondData(asAgent(world) { json(agent(it).agent) }) }
}
