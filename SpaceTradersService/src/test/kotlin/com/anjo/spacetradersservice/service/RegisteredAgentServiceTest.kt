package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.exception.UnreadableTokenException
import com.anjo.spacetradersservice.model.RegisteredAgent
import com.anjo.spacetradersservice.repository.RegisteredAgentRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.Instant

class RegisteredAgentServiceTest {
    private val reset = Instant.parse("2999-01-02T15:00:00Z")
    private val stored = RegisteredAgent("owner", "OLD", "written with another key", reset)
    private val repository = mockk<RegisteredAgentRepository>()
    private val cipher = mockk<TokenCipher>()
    private val service = RegisteredAgentService(repository, cipher)

    init {
        every { repository.findFirstByOwnerSubAndResetDateAfterOrderByResetDateDesc("owner", any()) } returns stored
        every { repository.save(any()) } answers { firstArg() }
        every { cipher.decrypt(any()) } throws IllegalStateException("bad tag")
        every { cipher.encrypt(any()) } returns "encrypted"
    }

    @Test
    fun `should name the token key when the stored token cannot be decrypted`() =
        runTest {
            // when & then
            shouldThrow<UnreadableTokenException> { service.findActiveToken("owner") }.message shouldContain "SPACETRADERS_TOKEN_KEY"
        }

    @Test
    fun `should replace the stored agent when the same reset has one already`() =
        runTest {
            // when
            service.save("owner", "NEW", "token", reset)

            // then
            stored.symbol shouldBe "NEW"
            stored.encryptedToken shouldBe "encrypted"
            verify(exactly = 1) { repository.save(stored) }
        }
}
