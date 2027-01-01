package com.anjo.spacetradersserver.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

enum class TradeType { EXPORT, IMPORT, EXCHANGE }

enum class TransactionType { PURCHASE, SELL }

@Serializable
data class MarketTransaction(
    val waypointSymbol: String,
    val shipSymbol: String,
    val tradeSymbol: String,
    val type: TransactionType,
    val units: Int,
    val pricePerUnit: Int,
    val totalPrice: Int,
    val timestamp: Instant,
)

@Serializable
data class MarketTradeGood(
    val symbol: String,
    val type: TradeType,
    val tradeVolume: Int,
    val supply: String,
    val activity: String? = null,
    val purchasePrice: Int,
    val sellPrice: Int,
)

@Serializable
data class Market(
    val symbol: String,
    val exports: List<Trait>,
    val imports: List<Trait>,
    val exchange: List<Trait>,
    val transactions: List<MarketTransaction>? = null,
    val tradeGoods: List<MarketTradeGood>? = null,
)
