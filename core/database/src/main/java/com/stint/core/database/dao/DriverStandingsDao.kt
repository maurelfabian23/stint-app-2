package com.stint.core.database.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.stint.core.model.DriverStanding

class DriverStandingsDao(
    private val dbProvider: () -> SQLiteDatabase
) {

    /**
     * Inserts or replaces all driver standings within an atomic transaction.
     */
    fun insertAll(standings: List<DriverStanding>) {
        if (standings.isEmpty()) return
        val db = dbProvider()
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.delete("driver_standings", null, null)
            for (driver in standings) {
                val values = ContentValues().apply {
                    put("driver_id", driver.driverId)
                    put("position", driver.position)
                    put("position_text", driver.positionText)
                    put("points", driver.points)
                    put("wins", driver.wins)
                    put("permanent_number", driver.permanentNumber)
                    put("code", driver.code)
                    put("given_name", driver.givenName)
                    put("family_name", driver.familyName)
                    put("nationality", driver.nationality)
                    put("constructor_id", driver.constructorId)
                    put("constructor_name", driver.constructorName)
                    put("poles", driver.poles)
                    put("headshot_url", driver.headshotUrl)
                    put("updated_at", now)
                }
                db.insertWithOnConflict("driver_standings", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Retrieves all driver standings ordered by position ascending.
     */
    fun getAll(): List<DriverStanding> {
        val db = dbProvider()
        val list = mutableListOf<DriverStanding>()
        val cursor = db.query(
            "driver_standings",
            null,
            null,
            null,
            null,
            null,
            "position ASC"
        )
        cursor.use {
            val idxDriverId = it.getColumnIndexOrThrow("driver_id")
            val idxPosition = it.getColumnIndexOrThrow("position")
            val idxPositionText = it.getColumnIndexOrThrow("position_text")
            val idxPoints = it.getColumnIndexOrThrow("points")
            val idxWins = it.getColumnIndexOrThrow("wins")
            val idxNumber = it.getColumnIndexOrThrow("permanent_number")
            val idxCode = it.getColumnIndexOrThrow("code")
            val idxGivenName = it.getColumnIndexOrThrow("given_name")
            val idxFamilyName = it.getColumnIndexOrThrow("family_name")
            val idxNationality = it.getColumnIndexOrThrow("nationality")
            val idxConstructorId = it.getColumnIndexOrThrow("constructor_id")
            val idxConstructorName = it.getColumnIndexOrThrow("constructor_name")
            val idxPoles = it.getColumnIndexOrThrow("poles")
            val idxHeadshot = it.getColumnIndexOrThrow("headshot_url")

            while (it.moveToNext()) {
                list.add(
                    DriverStanding(
                        position = it.getInt(idxPosition),
                        positionText = it.getString(idxPositionText),
                        points = it.getFloat(idxPoints),
                        wins = it.getInt(idxWins),
                        driverId = it.getString(idxDriverId),
                        permanentNumber = it.getString(idxNumber),
                        code = it.getString(idxCode),
                        givenName = it.getString(idxGivenName),
                        familyName = it.getString(idxFamilyName),
                        nationality = it.getString(idxNationality),
                        constructorId = it.getString(idxConstructorId),
                        constructorName = it.getString(idxConstructorName),
                        poles = it.getInt(idxPoles),
                        headshotUrl = if (it.isNull(idxHeadshot)) null else it.getString(idxHeadshot)
                    )
                )
            }
        }
        return list
    }

    /**
     * Clears all driver standings.
     */
    fun clear() {
        val db = dbProvider()
        db.delete("driver_standings", null, null)
    }
}
