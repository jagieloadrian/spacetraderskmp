package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.configuration.AgentToken
import com.anjo.spacetradersservice.service.MarketService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/market")
class MarketController(
    private val marketService: MarketService,
) {
    @GetMapping("/supply-chain")
    suspend fun getSupplyChain(
        @AgentToken token: String,
    ): Map<String, List<String>> = marketService.getSupplyChain(token)
}
