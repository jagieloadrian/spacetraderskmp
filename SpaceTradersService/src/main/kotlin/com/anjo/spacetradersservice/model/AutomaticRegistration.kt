package com.anjo.spacetradersservice.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id

@Entity
class AutomaticRegistration(
    @Id
    val ownerSub: String,
    @Column(nullable = false)
    val symbol: String,
    @Column(nullable = false)
    val faction: String,
)
