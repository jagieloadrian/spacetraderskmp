package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.model.ShipBot
import com.anjo.spacetradersservice.repository.ShipBotRepository
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.springframework.beans.factory.DisposableBean
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.core.NestedRuntimeException
import org.springframework.stereotype.Service
import java.time.Instant
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val logger = KotlinLogging.logger {}

private const val STATUS_LENGTH = 500
private val MIN_WAIT = 1.seconds
private val STOP_TIMEOUT = 5.seconds
private val RESUME_RETRY_WAIT = 2.seconds
private val RESET_CHECK_INTERVAL = 5.minutes

@Service
class BotService(
    private val repository: ShipBotRepository,
    private val runner: BotRunner,
    private val resets: ResetService,
) : DisposableBean {
    private data class Key(
        val ownerSub: String,
        val shipSymbol: String,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private val jobs = mutableMapOf<Key, Job>()

    @EventListener(ApplicationReadyEvent::class)
    fun resume() {
        scope.launch { while (!resumeBots()) delay(RESUME_RETRY_WAIT) }
        scope.launch {
            while (isActive) {
                try {
                    resets.registerMissingAgents()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logger.error(e) { "Checking for a server reset failed" }
                }
                delay(RESET_CHECK_INTERVAL)
            }
        }
    }

    suspend fun list(ownerSub: String): List<ShipBot> = withContext(Dispatchers.IO) { repository.findByOwnerSubOrderByShipSymbol(ownerSub) }

    suspend fun start(
        ownerSub: String,
        shipSymbol: String,
        task: BotTask,
    ): ShipBot =
        lock.withLock {
            jobs.remove(Key(ownerSub, shipSymbol))?.cancelAndJoin()
            val bot =
                withContext(Dispatchers.IO) {
                    val now = Instant.now()
                    val bot =
                        repository.findByOwnerSubAndShipSymbol(ownerSub, shipSymbol)
                            ?: ShipBot(ownerSub, shipSymbol, task, active = true, "", now)
                    bot.task = task
                    bot.active = true
                    bot.status = "Starting"
                    bot.updatedAt = now
                    repository.save(bot)
                }
            launchBot(bot)
            bot
        }

    suspend fun stop(
        ownerSub: String,
        shipSymbol: String,
    ) = lock.withLock {
        jobs.remove(Key(ownerSub, shipSymbol))?.cancelAndJoin()
        withContext(Dispatchers.IO) {
            repository.findByOwnerSubAndShipSymbol(ownerSub, shipSymbol)?.let { repository.delete(it) }
        }
    }

    override fun destroy() {
        val stopped = runBlocking { withTimeoutOrNull(STOP_TIMEOUT) { scope.coroutineContext.job.cancelAndJoin() } }
        if (stopped == null) logger.warn { "Some bots did not stop within $STOP_TIMEOUT" }
    }

    private suspend fun resumeBots(): Boolean =
        try {
            lock.withLock {
                withContext(Dispatchers.IO) { repository.findByActiveTrue() }
                    .filter { Key(it.ownerSub, it.shipSymbol) !in jobs }
                    .forEach(::launchBot)
            }
            true
        } catch (e: NestedRuntimeException) {
            logger.error(e) { "Could not load the bots, trying again" }
            false
        }

    private fun launchBot(bot: ShipBot) {
        jobs[Key(bot.ownerSub, bot.shipSymbol)] = scope.launch { run(bot) }
    }

    private suspend fun run(bot: ShipBot) {
        do {
            val step = runner.step(bot.ownerSub, bot.shipSymbol, bot.task)
            try {
                withContext(Dispatchers.IO) { record(bot, step) }
            } catch (e: NestedRuntimeException) {
                logger.error(e) { "Could not save the status of ship ${bot.shipSymbol}" }
            }
            delay(step.wait.coerceAtLeast(MIN_WAIT))
        } while (!step.finished)
    }

    private fun record(
        bot: ShipBot,
        step: BotStep,
    ) {
        val stored = repository.findByOwnerSubAndShipSymbol(bot.ownerSub, bot.shipSymbol) ?: return
        stored.status = step.status.take(STATUS_LENGTH)
        stored.active = !step.finished
        stored.updatedAt = Instant.now()
        repository.save(stored)
    }
}
