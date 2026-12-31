package com.anjo.spacetradersservice.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.Instant
import java.util.UUID

@Entity
class RegisteredAgent(
    @Column(nullable = false)
    val ownerSub: String,
    @Column(nullable = false)
    val symbol: String,
    @Column(nullable = false)
    val encryptedToken: String,
    @Column(nullable = false)
    val resetDate: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
        protected set
}
