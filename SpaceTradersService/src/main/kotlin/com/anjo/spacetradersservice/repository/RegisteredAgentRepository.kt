package com.anjo.spacetradersservice.repository

import com.anjo.spacetradersservice.model.RegisteredAgent
import org.springframework.data.repository.CrudRepository
import java.time.Instant
import java.util.UUID

interface RegisteredAgentRepository : CrudRepository<RegisteredAgent, UUID> {
    fun findFirstByOwnerSubAndResetDateAfterOrderByResetDateDesc(
        ownerSub: String,
        now: Instant,
    ): RegisteredAgent?

    fun existsByResetDate(resetDate: Instant): Boolean
}
