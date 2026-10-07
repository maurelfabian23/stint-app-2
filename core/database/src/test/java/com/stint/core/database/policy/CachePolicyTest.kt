package com.stint.core.database.policy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CachePolicyTest {

    @Test
    fun isFresh_recentRecord_returnsTrue() {
        val now = 10000000L
        val lastSync = now - (1000 * 60) // 1 minute ago
        val ttl = CachePolicy.TTL_STANDINGS_MS // 4 hours

        assertTrue(CachePolicy.isFresh(lastSync, ttl, now))
    }

    @Test
    fun isFresh_expiredRecord_returnsFalse() {
        val now = 10000000L
        val lastSync = now - (5 * 60 * 60 * 1000L) // 5 hours ago
        val ttl = CachePolicy.TTL_STANDINGS_MS // 4 hours

        assertFalse(CachePolicy.isFresh(lastSync, ttl, now))
    }

    @Test
    fun isFresh_zeroOrNegative_returnsFalse() {
        assertFalse(CachePolicy.isFresh(0L, 1000L, 2000L))
        assertFalse(CachePolicy.isFresh(1000L, 0L, 2000L))
    }

    @Test
    fun isFresh_futureTimestamp_returnsFalse() {
        val now = 10000000L
        val lastSync = now + 50000L // Clock skew into future
        assertFalse(CachePolicy.isFresh(lastSync, CachePolicy.TTL_STANDINGS_MS, now))
    }
}
