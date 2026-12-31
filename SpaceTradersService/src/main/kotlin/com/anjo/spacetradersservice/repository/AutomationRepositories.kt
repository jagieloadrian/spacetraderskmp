package com.anjo.spacetradersservice.repository

import com.anjo.spacetradersservice.model.AutomaticRegistration
import com.anjo.spacetradersservice.model.MarketPrice
import com.anjo.spacetradersservice.model.ShipBot
import org.springframework.data.repository.CrudRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

interface ShipBotRepository : CrudRepository<ShipBot, UUID> {
    fun findByActiveTrue(): List<ShipBot>

    fun findByOwnerSubOrderByShipSymbol(ownerSub: String): List<ShipBot>

    fun findByOwnerSubAndShipSymbol(
        ownerSub: String,
        shipSymbol: String,
    ): ShipBot?
}

interface MarketPriceRepository : CrudRepository<MarketPrice, UUID> {
    fun findBySystemSymbol(systemSymbol: String): List<MarketPrice>

    fun findByWaypointSymbol(waypointSymbol: String): List<MarketPrice>

    @Transactional
    fun deleteByObservedAtBefore(moment: Instant)
}

interface AutomaticRegistrationRepository : CrudRepository<AutomaticRegistration, String>
