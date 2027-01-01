package com.anjo.spacetradersserver

import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
import io.ktor.server.metrics.micrometer.MicrometerMetrics
import io.ktor.server.netty.EngineMain
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.header
import io.ktor.server.request.path
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random
import kotlin.time.Clock

private val logger = KotlinLogging.logger {}

fun main(args: Array<String>) = EngineMain.main(args)

suspend fun Application.main() {
    val config = loadAppConfig(environment.config)
    val source = openDatabase(config.database)
    monitor.subscribe(ApplicationStopped) { source.close() }
    val world = World(PostgresDocuments(source), config.game, Clock.System, Random.Default)
    world.start()
    world.play { logger.info { "Universe ready, reset ${game.resetId}, next reset ${game.nextReset}" } }
    gameModule(world, config.game)
}

fun Application.gameModule(
    world: World,
    settings: Settings,
) {
    val metrics = PrometheusMeterRegistry(PrometheusConfig.DEFAULT)
    install(MicrometerMetrics) { registry = metrics }
    install(StatusPages) {
        exception<GameException> { call, error -> call.respondError(error) }
        exception<Throwable> { call, error ->
            if (error is CancellationException) throw error
            logger.error(error) { "Request ${call.request.path()} failed" }
            call.respondError(GameException(500, "The server failed to handle the request", HttpStatusCode.InternalServerError))
        }
        status(HttpStatusCode.NotFound) { call, status -> call.respondError(GameException(404, "This route does not exist", status)) }
        status(
            HttpStatusCode.MethodNotAllowed,
        ) { call, status -> call.respondError(GameException(405, "This method is not allowed", status)) }
    }
    routing {
        get("/health/live") { call.respondText("ok") }
        get("/health/ready") {
            try {
                world.checkStore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.warn { "The database does not answer: ${e.message}" }
                gameError(503, "The database does not answer", HttpStatusCode.ServiceUnavailable)
            }
            call.respondText("ok")
        }
        get("/metrics") { call.respondText(metrics.scrape()) }
        route("/v2") { gameRoutes(world, settings) }
        if (settings.adminToken.isNotBlank()) route("/admin") { adminRoutes(world, settings) }
    }
}

private suspend fun ApplicationCall.respondError(error: GameException) {
    val body =
        buildJsonObject {
            put(
                "error",
                buildJsonObject {
                    put("message", error.message)
                    put("code", JsonPrimitive(error.code))
                    put("data", error.data ?: JsonNull)
                },
            )
        }
    respondText(body.toString(), ContentType.Application.Json, error.status)
}

@Serializable
private data class CreditGrant(
    val credits: Int,
)

private fun Route.adminRoutes(
    world: World,
    settings: Settings,
) {
    fun ApplicationCall.requireAdmin() {
        val token = request.header(HttpHeaders.Authorization)?.removePrefix("Bearer")?.trim()
        if (!sameSecret(token, settings.adminToken)) gameError(4104, "The admin token is not valid", HttpStatusCode.Unauthorized)
    }
    post("/reset") {
        call.requireAdmin()
        val seed =
            call.request.queryParameters["seed"]?.let {
                it.toLongOrNull()
                    ?: invalidInput("The seed is not a number")
            }
        val resetId =
            world.play {
                reset(seed ?: random.nextLong())
                game.resetId
            }
        logger.info { "The universe was reset, reset $resetId" }
        call.respondText("""{"data":{"resetId":"$resetId"}}""", ContentType.Application.Json)
    }
    post("/agents/{agent}/credits") {
        call.requireAdmin()
        val grant = call.body<CreditGrant>()
        val agent = world.play { earn(checkNotNull(call.parameters["agent"]), grant.credits) }
        call.respondText("""{"data":${gameJson.encodeToString(agent)}}""", ContentType.Application.Json)
    }
}
