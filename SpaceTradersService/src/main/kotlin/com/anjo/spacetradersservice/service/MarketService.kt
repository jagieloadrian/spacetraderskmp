package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.generated.apis.DataApi
import com.anjo.spacetradersservice.utils.prepareToken
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.stereotype.Service

@Service
class MarketService(
    private val dataApi: DataApi,
) {
    suspend fun getSupplyChain(token: String): Map<String, List<String>> =
        dataApi
            .getSupplyChain(prepareToken(token))
            .awaitSingle()
            .data.exportToImportMap
}
