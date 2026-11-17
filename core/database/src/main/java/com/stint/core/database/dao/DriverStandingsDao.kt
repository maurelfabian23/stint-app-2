package com.stint.core.database.dao

import com.stint.core.database.room.DriverStandingsRoomDao
import com.stint.core.database.room.toDomain
import com.stint.core.database.room.toEntity
import com.stint.core.model.DriverStanding

/** Domain-facing access to the cached driver standings (Room underneath). */
class DriverStandingsDao internal constructor(private val dao: DriverStandingsRoomDao) {

    /** Replaces the whole table atomically. An empty list is ignored (it never wipes good data). */
    fun insertAll(standings: List<DriverStanding>) {
        if (standings.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.replaceAll(standings.map { it.toEntity(now) })
    }

    fun getAll(): List<DriverStanding> = dao.getAll().map { it.toDomain() }

    fun clear() = dao.clear()
}
