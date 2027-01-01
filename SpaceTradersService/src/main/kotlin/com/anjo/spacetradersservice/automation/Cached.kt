package com.anjo.spacetradersservice.automation

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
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

class CachedByKey<T : Any>(
    private val lifetime: Duration,
) {
    private val entries = ConcurrentHashMap<String, Cached<T>>()

    val size get() = entries.size

    suspend fun get(
        key: String,
        load: suspend () -> T,
    ): T {
        val cached = entries.computeIfAbsent(key) { Cached(lifetime) }
        return cached.get {
            var isLoaded = false
            try {
                load().also { isLoaded = true }
            } finally {
                if (!isLoaded) entries.remove(key, cached)
            }
        }
    }

    fun remove(key: String) {
        entries.remove(key)
    }

    fun clear() = entries.clear()
}
