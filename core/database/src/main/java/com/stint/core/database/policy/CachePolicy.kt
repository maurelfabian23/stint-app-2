package com.stint.core.database.policy

object CachePolicy {
    // Time-To-Live durations
    const val TTL_CALENDAR_MS: Long = 24 * 60 * 60 * 1000L // 24 hours
    const val TTL_STANDINGS_MS: Long = 4 * 60 * 60 * 1000L // 4 hours
    const val TTL_LAST_RACE_MS: Long = 6 * 60 * 60 * 1000L // 6 hours
    const val TTL_DASHBOARD_MS: Long = 15 * 60 * 1000L     // 15 minutes

    // Unique Cache Keys
    const val KEY_CALENDAR = "calendar_season"
    const val KEY_DRIVER_STANDINGS = "driver_standings"
    const val KEY_CONSTRUCTOR_STANDINGS = "constructor_standings"
    const val KEY_LAST_RACE = "last_race"
    const val KEY_DASHBOARD = "dashboard"

    /**
     * Determines whether a cache record is fresh.
     */
    fun isFresh(lastSyncMs: Long, ttlMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lastSyncMs <= 0L || ttlMs <= 0L) return false
        val elapsed = nowMs - lastSyncMs
        return elapsed in 0 until ttlMs
    }
}
