package com.anjo.spacetradersservice.automation

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.TimeSource

class Cached<T : Any>(
    private val lifetime: Duration,
) {
    private class Entry<T>(
        val value: T,
        val loadedAt: ComparableTimeMark,
    )

    private val loading = Mutex()
    private var entry: Entry<T>? = null

    suspend fun get(load: suspend () -> T): T =
        loading.withLock {
            entry?.takeIf { it.loadedAt.elapsedNow() < lifetime }?.value
                ?: load().also { entry = Entry(it, TimeSource.Monotonic.markNow()) }
        }
}
