package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.generated.models.FactionsResponse
import com.anjo.spacetradersservice.service.FactionService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/factions")
class FactionsController(
    private val factionService: FactionService,
) {
    @GetMapping
    suspend fun getAllFactions(
        @RequestParam(required = false) page: Int = 1,
    ): FactionsResponse = factionService.getAllFactions(page)
}
