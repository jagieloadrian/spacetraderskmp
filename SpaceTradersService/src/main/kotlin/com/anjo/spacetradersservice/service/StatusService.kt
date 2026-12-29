package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.generated.apis.GlobalApi
import com.anjo.spacetradersservice.generated.models.DefaultSystemResponse
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.stereotype.Service

@Service
class StatusService(private val globalApi: GlobalApi) {

    suspend fun returnSystemInfo(): DefaultSystemResponse {
        with(globalApi.getStatus().awaitSingle()) {
            println(this)
            return this
        }
    }
}