package com.stint.core.database.dao

import com.stint.core.database.room.SessionResultsRoomDao
import com.stint.core.database.room.toDomain
import com.stint.core.database.room.toEntity
import com.stint.core.model.SessionResultRow

/** Domain-facing access to cached classifications of individual sessions (Room underneath). */
class SessionResultsDao internal constructor(private val dao: SessionResultsRoomDao) {

    /** Replaces the stored classification of one session atomically. An empty list is ignored. */
    fun saveSessionResults(season: String, round: String, sessionId: String, results: List<SessionResultRow>) {
        if (results.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.replace(season, round, sessionId, results.map { it.toEntity(season, round, sessionId, now) })
    }

    /** Classification of a session ordered by position (empty when not cached). */
    fun getSessionResults(season: String, round: String, sessionId: String): List<SessionResultRow> =
        dao.get(season, round, sessionId).map { it.toDomain() }

    /** Clears everything, or only a season / round / session when those filters are given. */
    fun clear(season: String? = null, round: String? = null, sessionId: String? = null) {
        when {
            season != null && round != null && sessionId != null -> dao.delete(season, round, sessionId)
            season != null && round != null -> dao.clearRound(season, round)
            season != null -> dao.clearSeason(season)
            else -> dao.clearAll()
        }
    }
}
