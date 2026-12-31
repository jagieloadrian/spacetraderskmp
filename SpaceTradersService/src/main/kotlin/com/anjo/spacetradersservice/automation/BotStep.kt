package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.model.BotTask
import kotlin.time.Duration

data class BotStep(
    val status: String,
    val wait: Duration = Duration.ZERO,
    val finished: Boolean = false,
)

interface BotRoutine {
    val task: BotTask

    suspend fun step(
        ship: Ship,
        token: String,
    ): BotStep
}
