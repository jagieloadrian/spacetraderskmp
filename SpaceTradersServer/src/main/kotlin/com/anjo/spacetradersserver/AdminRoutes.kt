package com.anjo.spacetradersserver

import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable

private val logger = KotlinLogging.logger {}

@Serializable
private data class CreditGrant(
    val credits: Int,
)

fun Route.adminRoutes(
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
        val grant = body<CreditGrant>()
        val agent = world.play { earn(checkNotNull(call.parameters["agent"]), grant.credits) }
        call.respondText("""{"data":${gameJson.encodeToString(agent)}}""", ContentType.Application.Json)
    }
}
