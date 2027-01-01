package com.anjo.spacetradersservice.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Version

@Entity
class AutomaticRegistration(
    @Id
    val ownerSub: String,
    @Column(nullable = false)
    var symbol: String,
    @Column(nullable = false)
    var faction: String,
) {
    @Version
    var version: Long? = null
        protected set

    override fun equals(other: Any?): Boolean = this === other || (other is AutomaticRegistration && ownerSub == other.ownerSub)

    override fun hashCode(): Int = ownerSub.hashCode()
}
