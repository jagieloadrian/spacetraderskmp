package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.automation.SystemAtlas
import com.anjo.spacetradersservice.configuration.AgentToken
import com.anjo.spacetradersservice.model.dto.TradingPlace
import com.anjo.spacetradersservice.service.MarketService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/market")
class MarketController(
    private val marketService: MarketService,
    private val atlas: SystemAtlas,
) {
    @GetMapping("/supply-chain")
    suspend fun getSupplyChain(
        @AgentToken token: String,
    ): Map<String, List<String>> = marketService.getSupplyChain(token)

    @GetMapping("/places/{systemId}")
    suspend fun getTradingPlaces(
        @PathVariable systemId: String,
    ): List<TradingPlace> =
        atlas.map(systemId).posts.map {
            TradingPlace(
                it.waypoint.symbol,
                it.waypoint.x,
                it.waypoint.y,
                sells = it.exports + it.exchange,
                buys = it.imports + it.exchange,
            )
        }
}
