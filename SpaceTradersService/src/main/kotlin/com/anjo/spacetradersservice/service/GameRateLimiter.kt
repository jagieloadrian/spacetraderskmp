package com.anjo.spacetradersservice.service

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class GameRateLimiter(
    requestsPerSecond: Int,
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
) {
    init {
        require(requestsPerSecond > 0) { "The limit of requests per second must be positive" }
    }

    private val mutex = Mutex()
    private val windows = listOf(Window(limit = requestsPerSecond, period = 1.seconds), Window(limit = 30, period = 60.seconds))

    suspend fun acquire() =
        mutex.withLock {
            var now = timeSource.markNow()
            while (windows.none { it.tryTake(now) }) {
                delay(windows.minOf { it.timeToNextSlot(now) })
                now = timeSource.markNow()
            }
        }

    private class Window(
        private val limit: Int,
        private val period: Duration,
    ) {
        private val taken = ArrayDeque<ComparableTimeMark>()

        fun tryTake(now: ComparableTimeMark): Boolean {
            while (taken.isNotEmpty() && now - taken.first() >= period) taken.removeFirst()
            return taken.size < limit && taken.add(now)
        }

        fun timeToNextSlot(now: ComparableTimeMark): Duration = period - (now - taken.first())
    }
}
