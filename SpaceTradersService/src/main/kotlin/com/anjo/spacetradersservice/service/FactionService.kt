package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.generated.apis.FactionsApi
import com.anjo.spacetradersservice.generated.models.FactionsResponse
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.stereotype.Service

@Service
class FactionService(
    private val factionsApi: FactionsApi,
) {
    suspend fun getAllFactions(page: Int): FactionsResponse =
        factionsApi
            .getFactions(page)
            .awaitSingle()
}
