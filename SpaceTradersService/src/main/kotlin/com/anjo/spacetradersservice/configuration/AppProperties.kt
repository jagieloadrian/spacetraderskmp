package com.anjo.spacetradersservice.configuration

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("app")
data class AppProperties(
    val baseUrl: String,
    val accountToken: String = "",
    val tokenKey: String,
    val allowedOrigins: List<String> = emptyList(),
    val requestsPerSecond: Int = 2,
)
