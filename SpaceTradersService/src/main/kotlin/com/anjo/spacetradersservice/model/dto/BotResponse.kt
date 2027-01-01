package com.anjo.spacetradersservice.model.dto

import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.model.ShipBot
import java.time.Instant

data class BotResponse(
    val shipSymbol: String,
    val task: BotTask,
    val active: Boolean,
    val status: String,
    val updatedAt: Instant,
)

fun ShipBot.toResponse() = BotResponse(shipSymbol, task, active, status, updatedAt)
