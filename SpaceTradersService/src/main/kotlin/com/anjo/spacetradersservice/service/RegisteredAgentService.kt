package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.exception.NoActiveAgentException
import com.anjo.spacetradersservice.model.RegisteredAgent
import com.anjo.spacetradersservice.repository.RegisteredAgentRepository
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service
import java.time.Instant

private val logger = KotlinLogging.logger {}

@Service
class RegisteredAgentService(
    private val repository: RegisteredAgentRepository,
    private val tokenCipher: TokenCipher,
) {
    suspend fun findActiveToken(ownerSub: String): String? {
        val agent = findActive(ownerSub) ?: return null
        return try {
            tokenCipher.decrypt(agent.encryptedToken)
        } catch (e: IllegalStateException) {
            unreadable(agent, e)
        } catch (e: IllegalArgumentException) {
            unreadable(agent, e)
        }
    }

    suspend fun getActiveToken(ownerSub: String): String =
        findActiveToken(ownerSub) ?: throw NoActiveAgentException("You have no agent in the current server reset")

    suspend fun save(
        ownerSub: String,
        symbol: String,
        token: String,
        resetDate: Instant,
    ) {
        val encryptedToken = tokenCipher.encrypt(token)
        val agent =
            findActive(ownerSub)?.takeIf { it.resetDate == resetDate }?.also {
                it.symbol = symbol
                it.encryptedToken = encryptedToken
            } ?: RegisteredAgent(ownerSub, symbol, encryptedToken, resetDate)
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

    private fun unreadable(
        agent: RegisteredAgent,
        cause: RuntimeException,
    ): String? {
        logger.error(cause) { "The token of agent ${agent.symbol} was encrypted with another key" }
        return null
    }

    private suspend fun findActive(ownerSub: String): RegisteredAgent? =
        withContext(Dispatchers.IO) {
            repository.findFirstByOwnerSubAndResetDateAfterOrderByResetDateDesc(ownerSub, Instant.now())
        }
}
