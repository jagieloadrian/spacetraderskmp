package com.anjo.spacetradersservice.model.dto

import com.anjo.spacetradersservice.generated.models.FactionSymbol
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Size

private const val MIN_SYMBOL_LENGTH = 3
private const val MAX_SYMBOL_LENGTH = 14

data class RegisterAgentRequest(
    val faction: FactionSymbol,
    @field:Size(min = MIN_SYMBOL_LENGTH, max = MAX_SYMBOL_LENGTH)
    val symbol: String,
    @field:Email
    val email: String? = null,
) {
    fun toGameRequest() = RegisterRequest(faction, symbol, email)
}
