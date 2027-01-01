package com.anjo.spacetradersservice.repository

import com.anjo.spacetradersservice.model.MarketPrice
import org.springframework.data.repository.CrudRepository
import java.time.Instant
import java.util.UUID

interface MarketPriceRepository : CrudRepository<MarketPrice, UUID> {
    fun findBySystemSymbol(systemSymbol: String): List<MarketPrice>

    fun findByWaypointSymbol(waypointSymbol: String): List<MarketPrice>

    fun deleteByObservedAtBefore(moment: Instant)
}
