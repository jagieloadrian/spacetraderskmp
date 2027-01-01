package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.generated.apis.AgentsApi
import com.anjo.spacetradersservice.generated.models.Agent
import com.anjo.spacetradersservice.utils.prepareToken
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.stereotype.Service

@Service
class AgentsService(
    private val agentsApi: AgentsApi,
) {
    suspend fun getMyAgent(token: String): Agent =
        agentsApi
            .getMyAgent(prepareToken(token))
            .awaitSingle()
            .data
}
