package com.stint.core.database.dao

import com.stint.core.database.policy.CachePolicy
import com.stint.core.database.room.CacheMetadataEntity
import com.stint.core.database.room.CacheMetadataRoomDao

/** Tracks when each cached collection was last synchronized and for how long it stays fresh. */
class CacheMetadataDao internal constructor(private val dao: CacheMetadataRoomDao) {

    /** `true` while `now < lastSync + ttl`; a missing record or a clock that went backwards is not fresh. */
    fun isCacheValid(cacheKey: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val entry = dao.get(cacheKey) ?: return false
        return CachePolicy.isFresh(entry.lastSyncTimestamp, entry.ttlMillis, nowMillis)
    }

    fun updateSync(cacheKey: String, ttlMillis: Long, nowMillis: Long = System.currentTimeMillis()) {
        dao.upsert(CacheMetadataEntity(cacheKey, lastSyncTimestamp = nowMillis, ttlMillis = ttlMillis))
    }

    fun invalidate(cacheKey: String) = dao.delete(cacheKey)

    fun clear() = dao.clear()
}
