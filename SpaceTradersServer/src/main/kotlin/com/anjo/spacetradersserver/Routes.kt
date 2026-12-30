package com.anjo.spacetradersserver

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement

private const val DEFAULT_LIMIT = 10
private const val MAX_LIMIT = 20
private const val LEADERS = 15
private val NO_EVENTS = JsonArray(emptyList())

@Serializable
private data class Destination(
    val waypointSymbol: String,
)

@Serializable
private data class FlightModeChange(
    val flightMode: String? = null,
)

@Serializable
private data class CargoRequest(
    val symbol: String,
    val units: Int,
)

@Serializable
private data class PartRequest(
    val symbol: String,
)

@Serializable
private data class DeliveryRequest(
    val shipSymbol: String,
    val tradeSymbol: String,
    val units: Int,
)

@Serializable
private data class RefuelRequest(
    val units: Int? = null,
    val fromCargo: Boolean = false,
)

@Serializable
private data class ExtractRequest(
    val survey: Survey? = null,
)

@Serializable
private data class RefineRequest(
    val produce: String,
)

@Serializable
private data class ShipRequest(
    val shipType: String,
    val waypointSymbol: String,
)

private inline fun <reified T> json(value: T): JsonElement = gameJson.encodeToJsonElement(value)

private fun fields(vararg entries: Pair<String, JsonElement>) = JsonObject(mapOf(*entries))

private suspend inline fun <reified T> RoutingContext.body(): T = call.body()

suspend inline fun <reified T> ApplicationCall.body(): T =
    try {
        gameJson.decodeFromString(receiveText().ifBlank { "{}" })
    } catch (_: SerializationException) {
        gameError(422, "The request body does not match the specification", UNPROCESSABLE)
    }

private fun RoutingContext.bearer() =
    call.request
        .header(HttpHeaders.Authorization)
        ?.removePrefix("Bearer")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

private fun RoutingContext.path(name: String): String = checkNotNull(call.parameters[name])

private suspend fun RoutingContext.respondJson(
    body: JsonElement,
    status: HttpStatusCode = HttpStatusCode.OK,
) = call.respondText(body.toString(), ContentType.Application.Json, status)

private suspend fun RoutingContext.respondData(
    data: JsonElement,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respondJson(fields("data" to data), status)

private suspend inline fun <reified T> RoutingContext.respondPage(items: List<T>) {
    val page = number("page", 1, 1..Int.MAX_VALUE)
    val limit = number("limit", DEFAULT_LIMIT, 1..MAX_LIMIT)
    val shown =
        items
            .asSequence()
            .drop(((page - 1L) * limit).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            .take(limit)
            .toList()
    respondJson(fields("data" to json(shown), "meta" to json(Meta(items.size, page, limit))))
}

private fun RoutingContext.number(
    name: String,
    default: Int,
    range: IntRange,
): Int {
    val text = call.request.queryParameters[name] ?: return default
    return text.toIntOrNull()?.takeIf { it in range } ?: gameError(422, "The parameter $name is not valid", UNPROCESSABLE)
}

fun Route.gameRoutes(
    world: World,
    settings: Settings,
) {
    suspend fun <R> RoutingContext.asAgent(block: Turn.(String) -> R): R {
        val token = bearer()
        return world.play { block(authenticate(token)) }
    }

    suspend fun <R> RoutingContext.asGuest(block: Turn.(String?) -> R): R {
        val token = bearer()
        return world.play { block(token?.let(::authenticate)) }
    }

    suspend fun RoutingContext.withShip(
        status: HttpStatusCode = HttpStatusCode.OK,
        block: Turn.(Ship) -> JsonElement,
    ) = respondData(asAgent { block(ship(it, path("ship"))) }, status)

    publicRoutes(world, settings) { block -> asGuest(block) }

    route("/my") {
        get("/agent") { respondData(asAgent { json(agent(it).agent) }) }
        get("/contracts") { respondPage(asAgent { contracts(it) }) }
        get("/contracts/{id}") { respondData(asAgent { json(contract(it, path("id"))) }) }
        post("/contracts/{id}/accept") {
            respondData(
                asAgent {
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
                asAgent {
                    val (contract, ship) = deliver(it, path("id"), request.shipSymbol, request.tradeSymbol, request.units)
                    fields("contract" to json(contract), "cargo" to json(ship.cargo))
                },
            )
        }
        post("/contracts/{id}/fulfill") {
            respondData(
                asAgent {
                    fulfill(it, path("id")).let { (agent, contract) ->
                        fields(
                            "agent" to json(agent),
                            "contract" to json(contract),
                        )
                    }
                },
            )
        }
        get("/ships") { respondPage(asAgent { fleet(it) }) }
        post("/ships") {
            val request = body<ShipRequest>()
            val bought = asAgent { purchaseShip(it, request.shipType, request.waypointSymbol) }
            respondData(
                fields("agent" to json(bought.agent), "ship" to json(bought.ship), "transaction" to json(bought.transaction)),
                HttpStatusCode.Created,
            )
        }
    }

    route("/my/ships/{ship}") {
        get { withShip { json(it) } }
        get("/cargo") { withShip { json(it.cargo) } }
        get("/nav") { withShip { json(it.nav) } }
        get("/mounts") { withShip { json(it.mounts) } }
        get("/modules") { withShip { json(it.modules) } }
        get("/cooldown") {
            val cooldown = asAgent { ship(it, path("ship")).cooldown }
            if (cooldown.remainingSeconds > 0) respondData(json(cooldown)) else call.respond(HttpStatusCode.NoContent)
        }
        post("/orbit") { withShip { fields("nav" to json(moor(it, "IN_ORBIT").nav)) } }
        post("/dock") { withShip { fields("nav" to json(moor(it, "DOCKED").nav)) } }
        post("/navigate") {
            val request = body<Destination>()
            withShip { ship ->
                navigate(ship, request.waypointSymbol).let {
                    fields(
                        "fuel" to json(it.fuel),
                        "nav" to json(it.nav),
                        "events" to NO_EVENTS,
                    )
                }
            }
        }
        post("/warp") {
            val request = body<Destination>()
            withShip { ship -> warp(ship, request.waypointSymbol).let { fields("fuel" to json(it.fuel), "nav" to json(it.nav)) } }
        }
        post("/jump") {
            val request = body<Destination>()
            withShip { ship ->
                val jump = jump(ship, request.waypointSymbol)
                fields(
                    "nav" to json(jump.ship.nav),
                    "cooldown" to json(jump.ship.cooldown),
                    "transaction" to json(jump.transaction),
                    "agent" to json(jump.agent),
                )
            }
        }
        patch("/nav") {
            val request = body<FlightModeChange>()
            withShip { ship ->
                setFlightMode(
                    ship,
                    request.flightMode,
                ).let { fields("nav" to json(it.nav), "fuel" to json(it.fuel), "events" to NO_EVENTS) }
            }
        }
        post("/refuel") {
            val request = body<RefuelRequest>()
            withShip { ship ->
                val refuelled = refuel(ship, request.units, request.fromCargo)
                fields(
                    "agent" to json(refuelled.agent),
                    "fuel" to json(refuelled.ship.fuel),
                    "cargo" to json(refuelled.ship.cargo),
                    "transaction" to json(refuelled.transaction),
                )
            }
        }
        post("/negotiate/contract") { withShip(HttpStatusCode.Created) { fields("contract" to json(negotiate(it))) } }
        cargoRoutes { status, block -> withShip(status, block) }
        workRoutes { status, block -> withShip(status, block) }
        yardRoutes { status, block -> withShip(status, block) }
    }
}

private typealias ShipAction = suspend RoutingContext.(HttpStatusCode, Turn.(Ship) -> JsonElement) -> Unit

private typealias GuestAction = suspend RoutingContext.(Turn.(String?) -> JsonElement) -> JsonElement

private fun Route.publicRoutes(
    world: World,
    settings: Settings,
    asGuest: GuestAction,
) {
    get("/") { respondJson(world.play { status(settings) }) }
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
    get("/agents") { respondPage(world.play { all(Kinds.agent).values.map { it.agent }.sortedBy { it.symbol } }) }
    get("/agents/{agent}") { respondData(world.play { json(agent(path("agent")).agent) }) }
    get("/factions") { respondPage(world.play { game.factions }) }
    get("/factions/{faction}") {
        respondData(
            world.play { json(game.factions.firstOrNull { it.symbol == path("faction") } ?: notFound("Faction ${path("faction")}")) },
        )
    }
    get("/market/supply-chain") { respondData(fields("exportToImportMap" to json(Catalog.supplyChain))) }
    get("/systems") { respondPage(world.play { all(Kinds.system).values.sortedBy { it.symbol } }) }
    route("/systems/{system}") {
        get { respondData(world.play { json(system(path("system"))) }) }
        get("/waypoints") {
            val type = call.request.queryParameters["type"]
            val traits =
                call.request.queryParameters
                    .getAll("traits")
                    .orEmpty()
            respondPage(
                world.play {
                    waypointsOf(path("system")).filter { waypoint ->
                        (type == null || waypoint.type == type) &&
                            traits.all { waypoint.has(it) }
                    }
                },
            )
        }
    }
    route("/systems/{system}/waypoints/{waypoint}") {
        get { respondData(asGuest { json(waypoint(path("waypoint")).asSeen()) }) }
        get("/market") { respondData(asGuest { json(market(path("waypoint"), it)) }) }
        get("/shipyard") { respondData(asGuest { json(shipyard(path("waypoint"), it)) }) }
        get("/jump-gate") { respondData(asGuest { json(find(Kinds.gate, path("waypoint")) ?: notFound("Jump gate ${path("waypoint")}")) }) }
        get("/construction") { respondData(asGuest { json(construction(path("waypoint"))) }) }
        post("/construction/supply") {
            val request = body<DeliveryRequest>()
            respondData(
                asGuest {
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

private fun Turn.status(settings: Settings): JsonElement {
    val agents = all(Kinds.agent).values
    val leaders = agents.sortedByDescending { it.agent.credits }.take(LEADERS)
    val explorers = agents.sortedByDescending { it.charts }.take(LEADERS)
    return fields(
        "status" to json("The local SpaceTraders server is online"),
        "version" to json("v2.3.0"),
        "resetDate" to json(game.startedAt.toString().substringBefore('T')),
        "description" to json("A self-hosted server that follows the SpaceTraders API"),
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
        "announcements" to NO_EVENTS,
        "links" to NO_EVENTS,
    )
}

private fun Route.cargoRoutes(withShip: ShipAction) {
    fun traded(trade: Trade) =
        fields(
            "agent" to json(trade.agent),
            "cargo" to json(trade.ship.cargo),
            "transaction" to json(trade.transaction),
        )
    post("/purchase") {
        val request = body<CargoRequest>()
        withShip(HttpStatusCode.Created) { traded(purchase(it, request.symbol, request.units)) }
    }
    post("/sell") {
        val request = body<CargoRequest>()
        withShip(HttpStatusCode.Created) { traded(sell(it, request.symbol, request.units)) }
    }
    post("/jettison") {
        val request = body<CargoRequest>()
        withShip(HttpStatusCode.OK) { ship ->
            ship.requireArrived()
            fields("cargo" to json(save(ship.unload(request.symbol, request.units)).cargo))
        }
    }
    post("/transfer") {
        val request = body<DeliveryRequest>()
        withShip(HttpStatusCode.OK) { fields("cargo" to json(transfer(it, request.shipSymbol, request.tradeSymbol, request.units).cargo)) }
    }
}

private fun Route.workRoutes(withShip: ShipAction) {
    fun extracted(result: Extracted) =
        fields(
            "cooldown" to json(result.ship.cooldown),
            "extraction" to json(result.extraction),
            "cargo" to json(result.ship.cargo),
            "modifiers" to json(result.modifiers),
            "events" to NO_EVENTS,
        )
    post("/survey") {
        withShip(HttpStatusCode.Created) { ship ->
            survey(ship).let { (surveyor, surveys) -> fields("cooldown" to json(surveyor.cooldown), "surveys" to json(surveys)) }
        }
    }
    post("/extract") {
        val request = body<ExtractRequest>()
        withShip(HttpStatusCode.Created) { extracted(extract(it, request.survey)) }
    }
    post("/extract/survey") {
        val survey = body<Survey>()
        withShip(HttpStatusCode.Created) { extracted(extract(it, survey)) }
    }
    post("/siphon") {
        withShip(HttpStatusCode.Created) { ship ->
            siphon(ship).let {
                fields(
                    "cooldown" to json(it.ship.cooldown),
                    "siphon" to json(it.extraction),
                    "cargo" to json(it.ship.cargo),
                    "events" to NO_EVENTS,
                )
            }
        }
    }
    post("/refine") {
        val request = body<RefineRequest>()
        withShip(HttpStatusCode.Created) { ship ->
            refine(ship, request.produce).let {
                fields(
                    "cargo" to json(it.ship.cargo),
                    "cooldown" to json(it.ship.cooldown),
                    "produced" to json(listOf(it.produced)),
                    "consumed" to json(listOf(it.consumed)),
                )
            }
        }
    }
    post("/chart") {
        withShip(HttpStatusCode.Created) { ship ->
            chart(ship).let { fields("chart" to json(it.chart), "waypoint" to json(it.waypoint), "agent" to json(it.agent)) }
        }
    }
    post("/scan/systems") {
        withShip(HttpStatusCode.Created) { ship -> fields("cooldown" to json(scan(ship).cooldown), "systems" to json(nearbySystems(ship))) }
    }
    post("/scan/waypoints") {
        withShip(HttpStatusCode.Created) { ship ->
            fields("cooldown" to json(scan(ship).cooldown), "waypoints" to json(waypointsOf(ship.nav.systemSymbol)))
        }
    }
    post("/scan/ships") {
        withShip(HttpStatusCode.Created) { ship -> fields("cooldown" to json(scan(ship).cooldown), "ships" to json(nearbyShips(ship))) }
    }
}

private fun Route.yardRoutes(withShip: ShipAction) {
    fun serviced(
        result: Serviced,
        parts: Pair<String, JsonElement>,
    ) = fields("agent" to json(result.agent), parts, "cargo" to json(result.ship.cargo), "transaction" to json(result.transaction))

    fun part(
        path: String,
        name: String,
        parts: (Ship) -> JsonElement,
        action: Turn.(Ship, String) -> Serviced,
    ) = post(path) {
        val request = body<PartRequest>()
        withShip(HttpStatusCode.Created) { ship -> action(ship, request.symbol).let { serviced(it, name to parts(it.ship)) } }
    }
    part("/mounts/install", "mounts", { json(it.mounts) }) { ship, symbol -> installMount(ship, symbol) }
    part("/mounts/remove", "mounts", { json(it.mounts) }) { ship, symbol -> removeMount(ship, symbol) }
    part("/modules/install", "modules", { json(it.modules) }) { ship, symbol -> installModule(ship, symbol) }
    part("/modules/remove", "modules", { json(it.modules) }) { ship, symbol -> removeModule(ship, symbol) }
    get("/scrap") { withShip(HttpStatusCode.OK) { fields("transaction" to json(scrapPrice(it))) } }
    post("/scrap") {
        withShip(HttpStatusCode.OK) { ship ->
            scrap(ship).let { (agent, transaction) -> fields("agent" to json(agent), "transaction" to json(transaction)) }
        }
    }
    get("/repair") { withShip(HttpStatusCode.OK) { fields("transaction" to json(repairPrice(it))) } }
    post("/repair") {
        withShip(HttpStatusCode.OK) { ship ->
            repair(ship).let { fields("agent" to json(it.agent), "ship" to json(it.ship), "transaction" to json(it.transaction)) }
        }
    }
}
