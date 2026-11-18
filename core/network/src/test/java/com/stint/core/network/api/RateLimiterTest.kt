package com.stint.core.network.api

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RateLimiterTest {

    @Test
    fun parallelCalls_areSpacedByTheMinimumInterval() = runTest {
        val limiter = RateLimiter(minIntervalMillis = 100, now = { currentTime })

        val startedAt = (1..4).map { async { limiter.limited { currentTime } } }.awaitAll()

        assertEquals("8 parallel snapshot requests must queue, not burst", listOf(0L, 100L, 200L, 300L), startedAt)
    }

    @Test
    fun aCallAfterAQuietPeriod_isNotDelayed() = runTest {
        val limiter = RateLimiter(minIntervalMillis = 100, now = { currentTime })
        limiter.limited { }
        kotlinx.coroutines.delay(1_000)

        val at = limiter.limited { currentTime }

        assertEquals(1_000L, at)
    }

    @Test
    fun theResultOfTheBlock_isReturned_andFailuresPropagate() = runTest {
        val limiter = RateLimiter(minIntervalMillis = 10, now = { currentTime })
        assertEquals(42, limiter.limited { 42 })
        try {
            limiter.limited { error("boom") }
        } catch (e: IllegalStateException) {
            assertEquals("boom", e.message)
        }
        // a failed call must not wedge the limiter
        assertEquals("ok", limiter.limited { "ok" })
    }
}
