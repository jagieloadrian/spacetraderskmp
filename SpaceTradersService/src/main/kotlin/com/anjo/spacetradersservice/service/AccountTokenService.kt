package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.configuration.AppProperties
import com.anjo.spacetradersservice.exception.NonValidActionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

private val TOKEN = Regex("[A-Za-z0-9._-]+")

@Service
class AccountTokenService(
    private val properties: AppProperties,
) {
    private val file = properties.accountTokenFile

    val editable = file != null && properties.accountToken.isBlank()

    suspend fun find(): String? =
        properties.accountToken.ifBlank {
            withContext(Dispatchers.IO) { file?.takeIf { it.exists() }?.readText() }
        }

    suspend fun save(token: String) {
        if (file == null || !editable) throw NonValidActionException("The account token is set in the configuration of the service")
        if (!TOKEN.matches(token)) throw NonValidActionException("This is not an account token")
        withContext(Dispatchers.IO) { file.writeText(token) }
    }
}
