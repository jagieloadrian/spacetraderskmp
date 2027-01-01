package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Cargo
import com.anjo.spacetradersserver.model.Cooldown
import com.anjo.spacetradersserver.model.Nav
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Route
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.Waypoint
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

const val ACCOUNT = "account-token"
const val ADMIN = "admin-token"

class MovableClock(
    var current: Instant = Instant.parse("2026-01-01T00:00:00Z"),
) : Clock {
    override fun now() = current

    fun advance(duration: Duration) {
        current += duration
    }
}

class MemoryDocuments(
    val saved: MutableMap<DocumentKey, String> = mutableMapOf(),
) : DocumentStore {
    var isAvailable = true

    override suspend fun checkConnection() = check(isAvailable) { "no connection" }

    override suspend fun load() = saved.toMap()

    override suspend fun save(
        changed: Map<DocumentKey, String>,
        removed: Set<DocumentKey>,
    ) {
        checkConnection()
        saved += changed
        saved -= removed
    }
}

data class Reply(
    val status: Int,
    val text: String,
) {
    val json: JsonObject by lazy { gameJson.parseToJsonElement(text).jsonObject }
    val data get() = json.getValue("data")
    val errorCode get() =
        json
            .getValue("error")
            .jsonObject
            .getValue("code")
            .jsonPrimitive.int

    inline fun <reified T> read(field: String? = null): T =
        gameJson.decodeFromJsonElement(if (field == null) data else data.jsonObject.getValue(field))
}

class TestGame(
    private val app: ApplicationTestBuilder,
    val world: World,
    val clock: MovableClock,
) {
    val specification = Specification()
    var token: String? = null

    suspend fun call(
        method: String,
        path: String,
        vararg fields: Pair<String, Any>,
        body: String? = null,
        bearer: String? = token,
    ): Reply {
        val content = body ?: buildJsonObject { fields.forEach { (name, value) -> put(name, jsonOf(value)) } }.toString()
        val response =
            app.client.request("/v2$path") {
                this.method = HttpMethod.parse(method)
                bearer?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                if (method != "GET") setBody(content)
            }
        val reply = Reply(response.status.value, response.bodyAsText())
        if (reply.status < 400) withClue("$method $path") { specification.check(method, path, reply) }
        return reply
    }

    suspend fun get(path: String) = call("GET", path)

    suspend fun post(
        path: String,
        vararg fields: Pair<String, Any>,
    ) = call("POST", path, *fields)

    suspend fun register(symbol: String = "TESTER"): Reply {
        val reply = call("POST", "/register", "symbol" to symbol, "faction" to "COSMIC", bearer = ACCOUNT)
        withClue(reply.text) { reply.status shouldBe 201 }
        token = reply.read("token")
        return reply
    }

    suspend fun ship(symbol: String): Ship = get("/my/ships/$symbol").read()

    suspend fun home(): List<Waypoint> =
        world.play {
            system(agent("TESTER").agent.headquarters.systemOf()).waypoints.map { waypoint(it.symbol) }
        }

    suspend fun change(
        symbol: String,
        block: Turn.(Ship) -> Ship,
    ) = world.play { save(block(reconcile(checkNotNull(find(Kinds.ship, symbol))))) }

    suspend fun place(
        symbol: String,
        at: String,
        status: NavStatus = NavStatus.DOCKED,
    ) = change(symbol) { ship ->
        val here = routeWaypoint(at)
        ship.copy(nav = Nav(here.systemSymbol, at, Route(here, here, now, now), status, "CRUISE"), cooldown = Cooldown(symbol))
    }

    suspend fun give(
        symbol: String,
        good: String,
        units: Int,
    ) = change(symbol) { ship -> ship.copy(cargo = Cargo(ship.cargo.capacity)).load(good, units) }
}

fun String.systemOf() = substringBeforeLast('-')

private fun jsonOf(value: Any) =
    when (value) {
        is Int -> JsonPrimitive(value)
        else -> JsonPrimitive(value.toString())
    }

fun playing(
    settings: Settings = Settings(seed = 7, accountToken = ACCOUNT, adminToken = ADMIN, systems = 20),
    store: DocumentStore = MemoryDocuments(),
    clock: MovableClock = MovableClock(),
    block: suspend TestGame.() -> Unit,
) = testApplication {
    val world = World(store, settings, clock, Random(1))
    world.start()
    application { gameModule(world, settings) }
    val game = TestGame(this, world, clock)
    game.block()
    withClue(
        game.specification.problems
            .distinct()
            .joinToString("\n"),
    ) { game.specification.problems.shouldBeEmpty() }
}
