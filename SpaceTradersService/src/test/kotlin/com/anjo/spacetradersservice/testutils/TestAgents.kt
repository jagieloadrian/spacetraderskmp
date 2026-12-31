package com.anjo.spacetradersservice.testutils

import com.anjo.spacetradersservice.model.RegisteredAgent
import com.anjo.spacetradersservice.repository.RegisteredAgentRepository
import com.anjo.spacetradersservice.service.TokenCipher
import io.restassured.RestAssured
import java.time.Duration
import java.time.Instant
import java.util.UUID

class TestAgents(
    private val repository: RegisteredAgentRepository,
    private val tokenCipher: TokenCipher,
) {
    fun signInWithoutAgent(): String = "user-${UUID.randomUUID()}".also { RestAssured.authentication = RestAssured.oauth2(it) }

    fun signIn(resetIn: Duration = Duration.ofDays(1)): String {
        val ownerSub = signInWithoutAgent()
        val token = UUID.randomUUID().toString()
        repository.save(RegisteredAgent(ownerSub, "symbol", tokenCipher.encrypt(token), Instant.now().plus(resetIn)))
        return token
    }
}
