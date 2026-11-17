package com.stint.core.database.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.stint.core.database.policy.CachePolicy

class CacheMetadataDao(
    private val dbProvider: () -> SQLiteDatabase
) {

    /**
     * Checks whether the cached entry for [cacheKey] is still fresh (current time < last_sync + ttl).
     * Returns false if no sync record exists or if the TTL has expired.
     */
    fun isCacheValid(cacheKey: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val db = dbProvider()
        val query = "SELECT last_sync_timestamp, ttl_millis FROM cache_metadata WHERE cache_key = ?"
        val cursor = db.rawQuery(query, arrayOf(cacheKey))
        return cursor.use {
            if (it.moveToFirst()) {
                val lastSync = it.getLong(0)
                val ttl = it.getLong(1)
                // CachePolicy.isFresh also rejects a negative elapsed time (clock moved backwards).
                CachePolicy.isFresh(lastSync, ttl, nowMillis)
            } else {
                false
            }
        }
    }

    /**
     * Updates or inserts the sync timestamp and TTL for [cacheKey].
     */
    fun updateSync(cacheKey: String, ttlMillis: Long, nowMillis: Long = System.currentTimeMillis()) {
        val db = dbProvider()
        val values = ContentValues().apply {
            put("cache_key", cacheKey)
            put("last_sync_timestamp", nowMillis)
            put("ttl_millis", ttlMillis)
        }
        db.insertWithOnConflict("cache_metadata", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /**
     * Invalidates the cache for [cacheKey] by removing its metadata record.
     */
    fun invalidate(cacheKey: String) {
        val db = dbProvider()
        db.delete("cache_metadata", "cache_key = ?", arrayOf(cacheKey))
    }

    /**
     * Clears all cache metadata.
     */
    fun clear() {
        val db = dbProvider()
        db.delete("cache_metadata", null, null)
    }
}
