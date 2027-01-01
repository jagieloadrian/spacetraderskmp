package com.anjo.spacetradersservice.model

import com.anjo.spacetradersservice.generated.models.MarketTradeGood
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Version
import java.time.Instant
import java.util.UUID

@Entity
class MarketPrice(
    @Column(nullable = false)
    val systemSymbol: String,
    @Column(nullable = false)
    val waypointSymbol: String,
    @Column(nullable = false)
    val tradeSymbol: String,
    good: MarketTradeGood,
    @Column(nullable = false)
    var observedAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
        protected set

    @Version
    var version: Long? = null
        protected set

    @Column(nullable = false)
    var type: String = good.type.value
        protected set

    @Column(nullable = false)
    var supply: String = good.supply.value
        protected set

    var activity: String? = good.activity?.value
        protected set

    @Column(nullable = false)
    var tradeVolume: Int = good.tradeVolume
        protected set

    @Column(nullable = false)
    var purchasePrice: Int = good.purchasePrice
        protected set

    @Column(nullable = false)
    var sellPrice: Int = good.sellPrice
        protected set

    fun update(
        good: MarketTradeGood,
        observedAt: Instant,
    ) {
        type = good.type.value
        supply = good.supply.value
        activity = good.activity?.value
        tradeVolume = good.tradeVolume
        purchasePrice = good.purchasePrice
        sellPrice = good.sellPrice
        this.observedAt = observedAt
    }

    override fun equals(other: Any?): Boolean = this === other || (other is MarketPrice && id != null && id == other.id)

    override fun hashCode(): Int = MarketPrice::class.hashCode()
}
