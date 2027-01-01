package com.anjo.spacetradersservice.repository

import com.anjo.spacetradersservice.model.ShipBot
import org.springframework.data.repository.CrudRepository
import java.util.UUID

interface ShipBotRepository : CrudRepository<ShipBot, UUID> {
    fun findByActiveTrue(): List<ShipBot>

    fun findByOwnerSubOrderByShipSymbol(ownerSub: String): List<ShipBot>

    fun findByOwnerSubAndShipSymbol(
        ownerSub: String,
        shipSymbol: String,
    ): ShipBot?
}
