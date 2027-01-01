package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.model.AutomaticRegistration
import com.anjo.spacetradersservice.repository.AutomaticRegistrationRepository
import com.anjo.spacetradersservice.service.RegisterService
import com.anjo.spacetradersservice.service.RegisteredAgentService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Optional

class ResetServiceTest {
    private val registrations = mockk<AutomaticRegistrationRepository>()
    private val registerService = mockk<RegisterService>(relaxed = true)
    private val registeredAgents = mockk<RegisteredAgentService>()
    private val service = ResetService(registrations, registeredAgents, registerService, mockk())

    @Test
    fun `should register only the player when the token of the player is rejected`() =
        runTest {
            // given
            val reset = Instant.parse("2999-01-01T00:00:00Z")
            coEvery { registerService.fetchNextReset() } returns reset
            coEvery { registeredAgents.forgetAfterEarlyReset("first", reset) } returns true
            coEvery { registerService.hasPlayableAgent(any()) } returns false
            val first = AutomaticRegistration("first", "FIRST", "COSMIC")
            every { registrations.findById("first") } returns Optional.of(first)
            every { registrations.findAll() } returns listOf(first, AutomaticRegistration("second", "SECOND", "COSMIC"))

            // when
            service.handleRejectedToken("first")

            // then
            coVerify(exactly = 1) { registerService.registerNewUser(any(), any()) }
            coVerify { registerService.registerNewUser(match { it.symbol == "FIRST" }, "first") }
        }

    @Test
    fun `should register the other users when one of them fails`() =
        runTest {
            // given
            every { registrations.findAll() } returns
                listOf(AutomaticRegistration("first", "FIRST", "COSMIC"), AutomaticRegistration("second", "SECOND", "COSMIC"))
            coEvery { registerService.hasPlayableAgent("first") } throws IllegalStateException("unreadable")
            coEvery { registerService.hasPlayableAgent("second") } returns false

            // when
            service.registerMissingAgents()

            // then
            coVerify { registerService.registerNewUser(match { it.symbol == "SECOND" }, "second") }
        }
}
