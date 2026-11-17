package com.stint.core.database.dao

import com.stint.core.database.room.ConstructorStandingsRoomDao
import com.stint.core.database.room.toDomain
import com.stint.core.database.room.toEntity
import com.stint.core.model.ConstructorStanding

/** Domain-facing access to the cached constructor standings (Room underneath). */
class ConstructorStandingsDao internal constructor(private val dao: ConstructorStandingsRoomDao) {

    /** Replaces the whole table atomically. An empty list is ignored (it never wipes good data). */
    fun insertAll(standings: List<ConstructorStanding>) {
        if (standings.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.replaceAll(standings.map { it.toEntity(now) })
    }

    fun getAll(): List<ConstructorStanding> = dao.getAll().map { it.toDomain() }

    fun clear() = dao.clear()
}
