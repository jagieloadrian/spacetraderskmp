package com.anjo.spacetradersservice

import org.springframework.boot.runApplication
import java.nio.file.Path
import java.security.SecureRandom
import java.util.Base64
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

private const val KEY_BYTES = 32

fun main(args: Array<String>) {
    System.getenv("LOCAL_TOKEN_KEY_FILE")?.let { System.setProperty("app.tokenKey", tokenKey(Path(it))) }
    runApplication<SpaceTradersServiceApplication>(*args)
}

fun tokenKey(file: Path): String {
    if (!file.exists()) {
        val key = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
        file.writeText(Base64.getEncoder().encodeToString(key))
    }
    return file.readText()
}
