package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.exception.NoActiveAgentException
import com.anjo.spacetradersservice.model.RegisteredAgent
import com.anjo.spacetradersservice.repository.RegisteredAgentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service
import java.time.Instant

@Service
class RegisteredAgentService(
    private val repository: RegisteredAgentRepository,
    private val tokenCipher: TokenCipher,
) {
    suspend fun findActiveToken(ownerSub: String): String? = findActive(ownerSub)?.let { tokenCipher.decrypt(it.encryptedToken) }

    suspend fun getActiveToken(ownerSub: String): String =
        findActiveToken(ownerSub) ?: throw NoActiveAgentException("You have no agent in the current server reset")

    suspend fun hasActiveAgent(ownerSub: String): Boolean = findActive(ownerSub) != null

    suspend fun save(
        ownerSub: String,
        symbol: String,
        token: String,
        resetDate: Instant,
    ) {
        val agent = RegisteredAgent(ownerSub, symbol, tokenCipher.encrypt(token), resetDate)
        withContext(Dispatchers.IO) { repository.save(agent) }
    }

    suspend fun forgetAfterEarlyReset(
        ownerSub: String,
        nextReset: Instant,
    ): Boolean {
        val agent = findActive(ownerSub) ?: return false
        if (agent.resetDate == nextReset) return false
        withContext(Dispatchers.IO) { repository.delete(agent) }
        return true
    }

    private suspend fun findActive(ownerSub: String): RegisteredAgent? =
        withContext(Dispatchers.IO) {
            repository.findFirstByOwnerSubAndResetDateAfterOrderByResetDateDesc(ownerSub, Instant.now())
        }
}
