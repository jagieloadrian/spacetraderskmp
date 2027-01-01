package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable

@Serializable
data class Meta(
    val total: Int,
    val page: Int,
    val limit: Int,
)
