package com.stint.core.network.api

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Spaces calls at least [minIntervalMillis] apart (a request-rate cap shared by every caller of one API).
 *
 * Jolpica allows 4 requests/s (and 500/hour): firing the 8 requests of a live snapshot in parallel
 * trips its throttling. Calls queue up here instead; none is dropped, each just waits its turn.
 */
class RateLimiter(
    private val minIntervalMillis: Long,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()
    private var nextAllowedAt = 0L

    /** Suspends until a call is allowed, then runs [block] (outside the lock, so calls still overlap in flight). */
    suspend fun <T> limited(block: suspend () -> T): T {
        mutex.withLock {
            val current = now()
            val wait = nextAllowedAt - current
            if (wait > 0) delay(wait)
            nextAllowedAt = maxOf(current, nextAllowedAt) + minIntervalMillis
        }
        return block()
    }

    companion object {
        /** Jolpica: 4 req/s burst. 300 ms spacing keeps a safety margin. */
        const val JOLPICA_INTERVAL_MS = 300L

        /** OpenF1 documents no limit but answers 429 when hit with parallel bursts: stay at ~3 req/s. */
        const val OPENF1_INTERVAL_MS = 350L
    }
}
