package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Faction
import io.ktor.server.request.path
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

fun Route.factionRoutes(world: World) {
    get("/factions") { respondPage(asGuest(world) { game.factions.map(::withDescription) }) }

    get("/factions/{faction}") {
        val symbol = path("faction")
        respondData(
            asGuest(world) { json(withDescription(game.factions.firstOrNull { it.symbol == symbol } ?: notFound("Faction $symbol"))) },
        )
    }
}
