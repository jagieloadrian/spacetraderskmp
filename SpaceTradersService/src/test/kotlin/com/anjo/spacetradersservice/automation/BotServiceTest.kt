package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.model.ShipBot
import com.anjo.spacetradersservice.repository.ShipBotRepository
import com.anjo.spacetradersservice.testutils.continuallyInRealTime
import com.anjo.spacetradersservice.testutils.eventuallyInRealTime
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.transaction.CannotCreateTransactionException
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class BotServiceTest {
    private val bot = ShipBot("owner", "SHIP-1", BotTask.MINING, active = true, "", Instant.now())
    private val repository = mockk<ShipBotRepository>()
    private val runner = mockk<BotRunner>()
    private val service = BotService(repository, runner, mockk(relaxed = true))

    init {
        every { repository.findByOwnerSubAndShipSymbol("owner", "SHIP-1") } returns bot
        every { repository.findByActiveTrue() } returns listOf(bot)
        every { repository.save(any()) } answers { firstArg() }
    }

    @AfterEach
    fun stopBots() = service.destroy()

    @Test
    fun `should run one loop per ship when a bot is started before the others resume`() =
        runTest {
            // given
            coEvery { runner.step("owner", "SHIP-1", BotTask.MINING) } returns BotStep("mining", 1.hours)
            service.start("owner", "SHIP-1", BotTask.MINING)

            // when
            service.resume()

            // then
            eventuallyInRealTime(5.seconds) { coVerify(atLeast = 1) { runner.step("owner", "SHIP-1", BotTask.MINING) } }
            continuallyInRealTime(300.milliseconds) { coVerify(atMost = 1) { runner.step("owner", "SHIP-1", BotTask.MINING) } }
        }

    @Test
    fun `should keep running when the database is not available`() =
        runTest {
            // given
            coEvery { runner.step("owner", "SHIP-1", BotTask.MINING) } returns BotStep("mining")
            service.start("owner", "SHIP-1", BotTask.MINING)

            // when
            every { repository.save(any()) } throws CannotCreateTransactionException("no connection")

            // then
            eventuallyInRealTime(5.seconds) { coVerify(atLeast = 3) { runner.step("owner", "SHIP-1", BotTask.MINING) } }
        }

    @Test
    fun `should resume the bots when the database answers later`() =
        runTest {
            // given
            coEvery { runner.step("owner", "SHIP-1", BotTask.MINING) } returns BotStep("mining", 1.hours)
            every { repository.findByActiveTrue() } throws CannotCreateTransactionException("no connection") andThen listOf(bot)

            // when
            service.resume()

            // then
            eventuallyInRealTime(10.seconds) { coVerify(atLeast = 1) { runner.step("owner", "SHIP-1", BotTask.MINING) } }
        }

    @Test
    fun `should go on with the old bot when the change cannot be saved`() =
        runTest {
            // given
            coEvery { runner.step("owner", "SHIP-1", BotTask.MINING) } returns BotStep("mining", 1.hours)
            service.start("owner", "SHIP-1", BotTask.MINING)
            eventuallyInRealTime(5.seconds) { coVerify(exactly = 1) { runner.step("owner", "SHIP-1", BotTask.MINING) } }
            every { repository.delete(any()) } throws CannotCreateTransactionException("no connection")

            // when
            shouldThrow<CannotCreateTransactionException> { service.stop("owner", "SHIP-1") }

            // then
            eventuallyInRealTime(5.seconds) { coVerify(exactly = 2) { runner.step("owner", "SHIP-1", BotTask.MINING) } }
        }

    @Test
    fun `should let the running step clean up when the service stops`() =
        runTest {
            // given
            val started = CompletableDeferred<Unit>()
            val cleaned = AtomicBoolean()
            coEvery { runner.step("owner", "SHIP-1", BotTask.MINING) } coAnswers {
                try {
                    started.complete(Unit)
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) { delay(200.milliseconds) }
                    cleaned.set(true)
                }
            }
            service.start("owner", "SHIP-1", BotTask.MINING)
            started.await()

            // when
            service.destroy()

            // then
            cleaned.get() shouldBe true
        }
}
