package com.anjo.spacetradersservice.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.Instant
import java.util.UUID

enum class BotTask { MINING, CONTRACTS, TRADING, SIPHONING, REFINING, JUMP_TRADING }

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
}
