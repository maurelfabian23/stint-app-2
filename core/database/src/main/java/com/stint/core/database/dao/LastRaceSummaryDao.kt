package com.stint.core.database.dao

import com.stint.core.database.room.LastRaceRoomDao
import com.stint.core.database.room.toDomain
import com.stint.core.database.room.toEntity
import com.stint.core.model.RaceResult

/** Domain-facing access to the cached summary of the last race (Room underneath). */
class LastRaceSummaryDao internal constructor(private val dao: LastRaceRoomDao) {

    /** Replaces the stored summary atomically. An empty list is ignored. */
    fun saveLastRace(raceName: String, results: List<RaceResult>) {
        if (results.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.replaceAll(results.map { it.toEntity(raceName, now) })
    }

    /** Race name and its classification ordered by position, or `null` when nothing is cached. */
    fun getLastRace(): Pair<String, List<RaceResult>>? {
        val rows = dao.getAll()
        if (rows.isEmpty()) return null
        return rows.first().raceName to rows.map { it.toDomain() }
    }

    fun clear() = dao.clear()
}
