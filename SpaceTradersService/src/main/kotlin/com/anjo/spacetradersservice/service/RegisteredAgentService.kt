package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.exception.NoActiveAgentException
import com.anjo.spacetradersservice.exception.UnreadableTokenException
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
            throw unreadable(agent, e)
        } catch (e: IllegalArgumentException) {
            throw unreadable(agent, e)
        }
    }

    suspend fun getActiveToken(ownerSub: String): String =
        findActiveToken(ownerSub) ?: throw NoActiveAgentException("You have no agent in the current server reset")

    suspend fun knowsReset(resetDate: Instant): Boolean = withContext(Dispatchers.IO) { repository.existsByResetDate(resetDate) }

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
    ): UnreadableTokenException {
        logger.error(cause) { "The token of agent ${agent.symbol} was encrypted with another key" }
        return UnreadableTokenException("The service cannot read the token of your agent, because SPACETRADERS_TOKEN_KEY has changed")
    }

    private suspend fun findActive(ownerSub: String): RegisteredAgent? =
        withContext(Dispatchers.IO) {
            repository.findFirstByOwnerSubAndResetDateAfterOrderByResetDateDesc(ownerSub, Instant.now())
        }
}
