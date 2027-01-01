package com.anjo.spacetradersservice

import com.anjo.spacetradersservice.utils.readSecret
import com.anjo.spacetradersservice.utils.writeSecret
import org.springframework.boot.runApplication
import java.nio.file.Path
import java.security.SecureRandom
import java.util.Base64
import kotlin.io.path.Path

private const val KEY_BYTES = 32

fun main(args: Array<String>) {
    System.getenv("LOCAL_TOKEN_KEY_FILE")?.let { System.setProperty("app.tokenKey", tokenKey(Path(it))) }
    runApplication<SpaceTradersServiceApplication>(*args)
}

fun tokenKey(file: Path): String = file.readSecret() ?: newKey().also(file::writeSecret)

private fun newKey(): String = Base64.getEncoder().encodeToString(ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes))
