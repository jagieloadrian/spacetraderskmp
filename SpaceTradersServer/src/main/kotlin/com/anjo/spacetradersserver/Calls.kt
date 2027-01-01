package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Meta
import com.anjo.spacetradersserver.model.Ship
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.request.path
import io.ktor.server.request.receive
import io.ktor.server.response.respondText
import io.ktor.server.routing.RoutingContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement

private const val DEFAULT_LIMIT = 10
private const val MAX_LIMIT = 20

internal val NOTHING = JsonArray(emptyList())

internal inline fun <reified T> json(value: T): JsonElement = gameJson.encodeToJsonElement(value)

internal fun fields(vararg entries: Pair<String, JsonElement>) = JsonObject(mapOf(*entries))

internal suspend inline fun <reified T> RoutingContext.body(): T = call.receive()

internal fun RoutingContext.bearer() =
    call.request
        .header(HttpHeaders.Authorization)
        ?.removePrefix("Bearer")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

internal fun RoutingContext.path(name: String): String = checkNotNull(call.parameters[name])

internal suspend fun RoutingContext.respondJson(
    body: JsonElement,
    status: HttpStatusCode = HttpStatusCode.OK,
) = call.respondText(body.toString(), ContentType.Application.Json, status)

internal suspend fun RoutingContext.respondData(
    data: JsonElement,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respondJson(fields("data" to data), status)

internal suspend inline fun <reified T> RoutingContext.respondPage(items: List<T>) {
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
    return text.toIntOrNull()?.takeIf { it in range } ?: invalidInput("The parameter $name is not valid")
}

internal suspend fun <R> RoutingContext.asAgent(
    world: World,
    block: Turn.(String) -> R,
): R {
    val token = bearer()
    return world.play { block(authenticate(token)) }
}

internal suspend fun <R> RoutingContext.asGuest(
    world: World,
    block: Turn.(String?) -> R,
): R {
    val token = bearer()
    return world.play { block(token?.let(::authenticate)) }
}

internal suspend fun RoutingContext.withShip(
    world: World,
    status: HttpStatusCode = HttpStatusCode.OK,
    block: Turn.(Ship) -> JsonElement,
) = respondData(asAgent(world) { block(ship(it, path("ship"))) }, status)
