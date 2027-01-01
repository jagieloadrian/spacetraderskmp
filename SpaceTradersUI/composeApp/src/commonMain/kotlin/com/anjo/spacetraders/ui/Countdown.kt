package com.anjo.spacetraders.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

val ARRIVAL_CHECK = 5.seconds

fun formatRemaining(remaining: Duration): String =
    remaining.coerceAtLeast(Duration.ZERO).toComponents { days, hours, minutes, seconds, _ ->
        val time = listOf(hours, minutes, seconds).joinToString(":") { it.toString().padStart(2, '0') }
        when (days) {
            0L -> time
            1L -> tr("1 day {0}", time)
            else -> tr("{0} days {1}", days, time)
        }
    }

@Composable
fun rememberRemaining(
    until: Instant,
    clock: Clock = Clock.System,
): Duration {
    val remaining by produceState(until - clock.now(), until, clock) {
        value = until - clock.now()
        while (value > Duration.ZERO) {
            delay(1.seconds)
            value = until - clock.now()
        }
    }
    return remaining.coerceAtLeast(Duration.ZERO)
}
