package com.stint.core.database.dao

import com.stint.core.database.room.GrandPrixRoomDao
import com.stint.core.database.room.joinGrandPrix
import com.stint.core.database.room.sessionEntities
import com.stint.core.database.room.toEntity
import com.stint.core.model.GrandPrix

/** Domain-facing access to the cached season calendar (Room underneath, sessions in their own table). */
class GrandPrixDao internal constructor(private val dao: GrandPrixRoomDao) {

    /** Replaces the whole calendar atomically. An empty list is ignored (it never wipes good data). */
    fun insertAll(races: List<GrandPrix>) {
        if (races.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.replaceAll(races.map { it.toEntity(now) }, races.flatMap { it.sessionEntities() })
    }

    /** All Grand Prix ordered by race date, each with its sessions in the original order. */
    fun getAll(): List<GrandPrix> {
        val (grandPrix, sessions) = dao.readAll()
        return joinGrandPrix(grandPrix, sessions)
    }

    fun clear() = dao.clear()
}
