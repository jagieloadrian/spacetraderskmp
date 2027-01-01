package com.anjo.spacetradersservice.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Version
import java.time.Instant
import java.util.UUID

@Entity
class ShipBot(
    @Column(nullable = false)
    val ownerSub: String,
    @Column(nullable = false)
    val shipSymbol: String,
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    var task: BotTask,
    @Column(nullable = false)
    var active: Boolean,
    @Column(nullable = false)
    var status: String,
    @Column(nullable = false)
    var updatedAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
        protected set

    @Version
    var version: Long? = null
        protected set

    override fun equals(other: Any?): Boolean = this === other || (other is ShipBot && id != null && id == other.id)

    override fun hashCode(): Int = ShipBot::class.hashCode()
}
