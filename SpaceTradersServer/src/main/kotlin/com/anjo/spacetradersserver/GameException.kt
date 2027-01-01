package com.anjo.spacetradersserver

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonElement

class GameException(
    val code: Int,
    message: String,
    val status: HttpStatusCode = HttpStatusCode.BadRequest,
    val data: JsonElement? = null,
) : Exception(message)

fun gameError(
    code: Int,
    message: String,
    status: HttpStatusCode = HttpStatusCode.BadRequest,
): Nothing = throw GameException(code, message, status)

private const val INVALID_INPUT = 3001

fun inputError(message: String) = GameException(INVALID_INPUT, message, HttpStatusCode.UnprocessableEntity)

fun invalidInput(message: String): Nothing = throw inputError(message)

fun notFound(what: String): Nothing = gameError(404, "$what was not found", HttpStatusCode.NotFound)
