package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.automation.SystemAtlas
import com.anjo.spacetradersservice.exception.MissingAccountTokenException
import com.anjo.spacetradersservice.exception.TokenNotSavedException
import com.anjo.spacetradersservice.generated.apis.GlobalApi
import com.anjo.spacetradersservice.generated.models.DefaultSystemResponse
import com.anjo.spacetradersservice.generated.models.FactionSymbol
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import com.anjo.spacetradersservice.generated.models.RegisterResponse
import com.anjo.spacetradersservice.testutils.readJson
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.springframework.transaction.CannotCreateTransactionException
import reactor.core.publisher.Mono
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue
import kotlin.test.Test

class RegisterServiceTest {
    private val globalApi = mockk<GlobalApi>()
    private val agents = mockk<RegisteredAgentService>()
    private val accountToken = mockk<AccountTokenService>()
    private val prices = mockk<MarketPriceService>(relaxed = true)
    private val atlas = mockk<SystemAtlas>(relaxed = true)
    private val service = RegisterService(globalApi, agents, accountToken, mockk(), prices, atlas)
    private val request = RegisterRequest(faction = FactionSymbol.CULT, symbol = "symbol")

    init {
        val mapper = jacksonObjectMapper()
        every { globalApi.getStatus() } returns
            Mono.just(mapper.readValue<DefaultSystemResponse>(readJson("/jsonresponses/statusResponse.json")))
        every { globalApi.register(any(), any()) } returns
            Mono.just(mapper.readValue<RegisterResponse>(readJson("/jsonresponses/registerResponse.json")))
        coEvery { accountToken.find() } returns "account"
        coEvery { agents.findActiveToken(any()) } returns null
        coEvery { agents.save(any(), any(), any(), any()) } returns Unit
        coEvery { agents.knowsReset(any()) } returns false
    }

    @Test
    fun `should not call the game when the account token is missing`() =
        runTest {
            // given
            coEvery { accountToken.find() } returns null

            // when & then
            shouldThrow<MissingAccountTokenException> { service.registerNewUser(request, "sub") }
            verify(exactly = 0) { globalApi.register(any(), any()) }
        }

    @Test
    fun `should store the token when the database answers again`() =
        runTest {
            // given
            coEvery { agents.save(any(), any(), any(), any()) } throws CannotCreateTransactionException("down") andThen Unit

            // when
            service.registerNewUser(request, "sub")

            // then
            coVerify(exactly = 2) { agents.save("sub", any(), any(), any()) }
            verify(exactly = 1) { globalApi.register(any(), any()) }
        }

    @Test
    fun `should tell that the agent is lost when its token cannot be stored`() =
        runTest {
            // given
            coEvery { agents.save(any(), any(), any(), any()) } throws CannotCreateTransactionException("down")

            // when
            val error = shouldThrow<TokenNotSavedException> { service.registerNewUser(request, "sub") }

            // then
            error.message shouldContain "choose another name"
        }

    @Test
    fun `should keep the prices when the service was restarted during the same reset`() =
        runTest {
            // given
            coEvery { agents.knowsReset(any()) } returns true

            // when
            service.registerNewUser(request, "sub")

            // then
            coVerify(exactly = 0) { prices.forgetBefore(any()) }
        }

    @Test
    fun `should keep the prices when the game refuses the registration`() =
        runTest {
            // given
            every { globalApi.register(any(), any()) } returns Mono.error(IllegalStateException("The name is taken"))

            // when
            shouldThrow<IllegalStateException> { service.registerNewUser(request, "sub") }

            // then
            coVerify(exactly = 0) { prices.forgetBefore(any()) }
        }

    @Test
    fun `should forget the old universe once when the server has a new reset date`() =
        runTest {
            // given
            coEvery { agents.knowsReset(any()) } returnsMany listOf(false, true)

            // when
            service.registerNewUser(request, "first")
            service.registerNewUser(request, "second")

            // then
            coVerify(exactly = 1) { prices.forgetBefore(any()) }
            verify(exactly = 1) { atlas.clear() }
        }
}
