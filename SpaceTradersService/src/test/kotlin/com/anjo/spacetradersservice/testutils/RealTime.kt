package com.anjo.spacetradersservice.testutils

import io.kotest.assertions.nondeterministic.continually
import io.kotest.assertions.nondeterministic.eventually
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Duration

suspend fun eventuallyInRealTime(
    duration: Duration,
    check: suspend () -> Unit,
) = withContext(Dispatchers.Default) { eventually(duration) { check() } }

suspend fun continuallyInRealTime(
    duration: Duration,
    check: suspend () -> Unit,
) = withContext(Dispatchers.Default) { continually(duration) { check() } }
