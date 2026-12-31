package com.anjo.spacetradersservice.model.dto

import com.anjo.spacetradersservice.generated.models.Agent
import com.anjo.spacetradersservice.generated.models.Contract
import com.anjo.spacetradersservice.generated.models.Faction
import com.anjo.spacetradersservice.generated.models.RegisterResponseData
import com.anjo.spacetradersservice.generated.models.Ship

data class RegistrationResult(
    val agent: Agent,
    val contract: Contract,
    val faction: Faction,
    val ships: List<Ship>,
)

fun RegisterResponseData.toResult() = RegistrationResult(agent, contract, faction, ships.orEmpty())
