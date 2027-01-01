package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.model.AutomaticRegistration
import com.anjo.spacetradersservice.repository.AutomaticRegistrationRepository
import com.anjo.spacetradersservice.service.RegisterService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ResetServiceTest {
    private val registrations = mockk<AutomaticRegistrationRepository>()
    private val registerService = mockk<RegisterService>(relaxed = true)
    private val service = ResetService(registrations, mockk(), registerService, mockk())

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
