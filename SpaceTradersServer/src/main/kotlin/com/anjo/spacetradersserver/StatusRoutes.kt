package com.anjo.spacetradersserver

import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

private const val LEADERS = 15

fun Route.statusRoutes(
    world: World,
    settings: Settings,
) {
    get("/") { respondJson(world.play { status(settings) }) }
}

private fun Turn.status(settings: Settings): JsonElement {
    val agents = all(Kinds.agent).values
    val leaders = agents.sortedByDescending { it.agent.credits }.take(LEADERS)
    val explorers = agents.sortedByDescending { it.charts }.take(LEADERS)
    return fields(
        "status" to json("The local SpaceTraders server is online"),
        "version" to json("v2.3.0"),
        "resetDate" to json(game.startedAt.toString().substringBefore('T')),
        "description" to json("A self-hosted server that follows the SpaceTraders API"),
        "health" to fields("lastMarketUpdate" to json(now)),
        "stats" to
            fields(
                "agents" to json(agents.size),
                "ships" to json(all(Kinds.ship).size),
                "systems" to json(settings.systems),
                "waypoints" to json(all(Kinds.waypoint).size),
            ),
        "leaderboards" to
            fields(
                "mostCredits" to
                    JsonArray(leaders.map { fields("agentSymbol" to json(it.agent.symbol), "credits" to json(it.agent.credits)) }),
                "mostSubmittedCharts" to
                    JsonArray(explorers.map { fields("agentSymbol" to json(it.agent.symbol), "chartCount" to json(it.charts)) }),
            ),
        "serverResets" to fields("next" to json(game.nextReset), "frequency" to json("every ${settings.resetInterval}")),
        "announcements" to NOTHING,
        "links" to NOTHING,
    )
}
