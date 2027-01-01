package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class ContractPayment(
    val onAccepted: Int,
    val onFulfilled: Int,
)

@Serializable
data class ContractDelivery(
    val tradeSymbol: String,
    val destinationSymbol: String,
    val unitsRequired: Int,
    val unitsFulfilled: Int = 0,
)

@Serializable
data class ContractTerms(
    val deadline: Instant,
    val payment: ContractPayment,
    val deliver: List<ContractDelivery>,
)

@Serializable
data class Contract(
    val id: String,
    val factionSymbol: String,
    val type: String,
    val terms: ContractTerms,
    val accepted: Boolean,
    val fulfilled: Boolean,
    val expiration: Instant,
    val deadlineToAccept: Instant,
)
