package com.anjo.spacetradersserver

import io.ktor.server.routing.Route

fun Route.gameRoutes(
    world: World,
    settings: Settings,
) {
    statusRoutes(world, settings)
    agentRoutes(world)
    factionRoutes(world)
    systemRoutes(world)
    contractRoutes(world)
    fleetRoutes(world)
    navigationRoutes(world)
    cargoRoutes(world)
    miningRoutes(world)
    explorationRoutes(world)
    shipyardRoutes(world)
}
