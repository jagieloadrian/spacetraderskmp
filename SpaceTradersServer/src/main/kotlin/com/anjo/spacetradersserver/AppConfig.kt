package com.anjo.spacetradersserver

import io.ktor.server.config.ApplicationConfig
import kotlin.time.Duration.Companion.days

private const val MIN_SYSTEMS = 10
private const val MAX_SYSTEMS = 5_000

data class AppConfig(
    val database: DatabaseSettings,
    val game: Settings,
)

fun loadAppConfig(config: ApplicationConfig): AppConfig {
    val problems = mutableListOf<String>()

    fun text(path: String) = config.propertyOrNull(path)?.getString().orEmpty()

    fun required(path: String) = text(path).also { if (it.isBlank()) problems += "$path is missing" }

    fun <T : Any> parsed(
        path: String,
        fallback: T,
        parse: (String) -> T?,
    ): T = parse(text(path)) ?: fallback.also { problems += "$path is not valid" }

    val database = DatabaseSettings(required("database.url"), required("database.username"), required("database.password"))
    val game =
        Settings(
            seed = parsed("game.seed", 0L) { it.toLongOrNull() },
            accountToken = required("game.accountToken"),
            adminToken = text("game.adminToken"),
            systems = parsed("game.systems", MIN_SYSTEMS) { value -> value.toIntOrNull()?.takeIf { it in MIN_SYSTEMS..MAX_SYSTEMS } },
            timeScale = parsed("game.timeScale", 1.0) { value -> value.toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() } },
            resetInterval = parsed("game.resetDays", 1.days) { value -> value.toIntOrNull()?.takeIf { it > 0 }?.days },
        )
    check(problems.isEmpty()) { "Invalid configuration: ${problems.joinToString("; ")}" }
    return AppConfig(database, game)
}
