package com.anjo.spacetradersservice.model.dto

data class RegistrationSettings(
    val enabled: Boolean,
    val symbol: String? = null,
    val faction: String? = null,
)
