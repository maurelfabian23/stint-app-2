package com.stint.core.database.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.stint.core.model.ConstructorStanding

class ConstructorStandingsDao(
    private val dbProvider: () -> SQLiteDatabase
) {

    /**
     * Inserts or replaces all constructor standings within an atomic transaction.
     */
    fun insertAll(standings: List<ConstructorStanding>) {
        if (standings.isEmpty()) return
        val db = dbProvider()
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.delete("constructor_standings", null, null)
            for (constructor in standings) {
                val values = ContentValues().apply {
                    put("constructor_id", constructor.constructorId)
                    put("position", constructor.position)
                    put("position_text", constructor.positionText)
                    put("points", constructor.points)
                    put("wins", constructor.wins)
                    put("name", constructor.name)
                    put("nationality", constructor.nationality)
                    put("poles", constructor.poles)
                    put("logo_url", constructor.logoUrl)
                    put("updated_at", now)
                }
                db.insertWithOnConflict("constructor_standings", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Retrieves all constructor standings ordered by position ascending.
     */
    fun getAll(): List<ConstructorStanding> {
        val db = dbProvider()
        val list = mutableListOf<ConstructorStanding>()
        val cursor = db.query(
            "constructor_standings",
            null,
            null,
            null,
            null,
            null,
            "position ASC"
        )
        cursor.use {
            val idxConstructorId = it.getColumnIndexOrThrow("constructor_id")
            val idxPosition = it.getColumnIndexOrThrow("position")
            val idxPositionText = it.getColumnIndexOrThrow("position_text")
            val idxPoints = it.getColumnIndexOrThrow("points")
            val idxWins = it.getColumnIndexOrThrow("wins")
            val idxName = it.getColumnIndexOrThrow("name")
            val idxNationality = it.getColumnIndexOrThrow("nationality")
            val idxPoles = it.getColumnIndexOrThrow("poles")
            val idxLogoUrl = it.getColumnIndexOrThrow("logo_url")

            while (it.moveToNext()) {
                list.add(
                    ConstructorStanding(
                        position = it.getInt(idxPosition),
                        positionText = it.getString(idxPositionText),
                        points = it.getFloat(idxPoints),
                        wins = it.getInt(idxWins),
                        constructorId = it.getString(idxConstructorId),
                        name = it.getString(idxName),
                        nationality = it.getString(idxNationality),
                        poles = it.getInt(idxPoles),
                        logoUrl = if (it.isNull(idxLogoUrl)) null else it.getString(idxLogoUrl)
                    )
                )
            }
        }
        return list
    }

    /**
     * Clears all constructor standings.
     */
    fun clear() {
        val db = dbProvider()
        db.delete("constructor_standings", null, null)
    }
}
