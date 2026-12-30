package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.configuration.AppProperties
import com.anjo.spacetradersservice.exception.MissingAccountTokenException
import com.anjo.spacetradersservice.generated.apis.GlobalApi
import com.anjo.spacetradersservice.generated.models.FactionSymbol
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import io.kotest.assertions.throwables.shouldThrow
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class RegisterServiceTest {
    @Test
    fun `should not call the game when the account token is missing`() =
        runTest {
            // given
            val globalApi = mockk<GlobalApi>()
            val properties = AppProperties(baseUrl = "", accountToken = "", tokenKey = "")
            val registerService = RegisterService(globalApi, mockk<RegisteredAgentService>(), AccountTokenService(properties), mockk())
            val request = RegisterRequest(faction = FactionSymbol.CULT, symbol = "symbol")

            // when & then
            shouldThrow<MissingAccountTokenException> { registerService.registerNewUser(request, "sub") }
            verify(exactly = 0) { globalApi.register(any(), any()) }
        }
}
