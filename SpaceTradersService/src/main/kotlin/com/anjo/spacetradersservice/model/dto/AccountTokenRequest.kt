package com.anjo.spacetradersservice.model.dto

import jakarta.validation.constraints.Pattern

class AccountTokenRequest(
    @field:Pattern(regexp = "\\s*[A-Za-z0-9._-]+\\s*", message = "must be an account token")
    val token: String,
)
