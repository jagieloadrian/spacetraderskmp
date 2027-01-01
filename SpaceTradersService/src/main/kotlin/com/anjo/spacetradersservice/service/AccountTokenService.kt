package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.configuration.AppProperties
import com.anjo.spacetradersservice.exception.NonValidActionException
import com.anjo.spacetradersservice.utils.readSecret
import com.anjo.spacetradersservice.utils.writeSecret
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service

@Service
class AccountTokenService(
    private val properties: AppProperties,
) {
    private val file = properties.accountTokenFile

    val editable = file != null && properties.accountToken.isBlank()

    suspend fun find(): String? =
        properties.accountToken.ifBlank {
            withContext(Dispatchers.IO) { file?.readSecret() }
        }

    suspend fun save(token: String) {
        if (file == null || !editable) throw NonValidActionException("The account token is set in the configuration of the service")
        withContext(Dispatchers.IO) { file.writeSecret(token) }
    }
}
