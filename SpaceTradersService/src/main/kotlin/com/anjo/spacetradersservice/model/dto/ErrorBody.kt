package com.anjo.spacetradersservice.model.dto

data class ErrorBody(
    val error: String,
    val message: String,
    val details: List<String> = emptyList(),
)
