package com.stint.core.database.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.stint.core.model.RaceResult

class LastRaceSummaryDao(
    private val dbProvider: () -> SQLiteDatabase
) {

    /**
     * Saves the last race summary and its results in an atomic transaction.
     */
    fun saveLastRace(raceName: String, results: List<RaceResult>) {
        if (results.isEmpty()) return
        val db = dbProvider()
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.delete("last_race_summary", null, null)
            for (item in results) {
                val values = ContentValues().apply {
                    put("race_name", raceName)
                    put("position", item.position)
                    put("position_text", item.positionText)
                    put("points", item.points)
                    put("number", item.number)
                    put("driver_id", item.driverId)
                    put("code", item.code)
                    put("given_name", item.givenName)
                    put("family_name", item.familyName)
                    put("nationality", item.nationality)
                    put("constructor_id", item.constructorId)
                    put("constructor_name", item.constructorName)
                    put("status", item.status)
                    put("time", item.time)
                    put("fastest_lap_time", item.fastestLapTime)
                    put("updated_at", now)
                }
                db.insertWithOnConflict("last_race_summary", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Retrieves the last race summary pair (RaceName to List of RaceResult) ordered by position ascending.
     */
    fun getLastRace(): Pair<String, List<RaceResult>>? {
        val db = dbProvider()
        val results = mutableListOf<RaceResult>()
        var raceName: String? = null

        val cursor = db.query(
            "last_race_summary",
            null,
            null,
            null,
            null,
            null,
            "position ASC"
        )
        cursor.use {
            val idxRaceName = it.getColumnIndexOrThrow("race_name")
            val idxPosition = it.getColumnIndexOrThrow("position")
            val idxPositionText = it.getColumnIndexOrThrow("position_text")
            val idxPoints = it.getColumnIndexOrThrow("points")
            val idxNumber = it.getColumnIndexOrThrow("number")
            val idxDriverId = it.getColumnIndexOrThrow("driver_id")
            val idxCode = it.getColumnIndexOrThrow("code")
            val idxGivenName = it.getColumnIndexOrThrow("given_name")
            val idxFamilyName = it.getColumnIndexOrThrow("family_name")
            val idxNationality = it.getColumnIndexOrThrow("nationality")
            val idxConstructorId = it.getColumnIndexOrThrow("constructor_id")
            val idxConstructorName = it.getColumnIndexOrThrow("constructor_name")
            val idxStatus = it.getColumnIndexOrThrow("status")
            val idxTime = it.getColumnIndexOrThrow("time")
            val idxFastestLap = it.getColumnIndexOrThrow("fastest_lap_time")

            while (it.moveToNext()) {
                if (raceName == null) {
                    raceName = it.getString(idxRaceName)
                }
                results.add(
                    RaceResult(
                        position = it.getInt(idxPosition),
                        positionText = it.getString(idxPositionText),
                        points = it.getFloat(idxPoints),
                        number = it.getString(idxNumber),
                        driverId = it.getString(idxDriverId),
                        code = it.getString(idxCode),
                        givenName = it.getString(idxGivenName),
                        familyName = it.getString(idxFamilyName),
                        nationality = it.getString(idxNationality),
                        constructorId = it.getString(idxConstructorId),
                        constructorName = it.getString(idxConstructorName),
                        status = it.getString(idxStatus),
                        time = if (it.isNull(idxTime)) null else it.getString(idxTime),
                        fastestLapTime = if (it.isNull(idxFastestLap)) null else it.getString(idxFastestLap)
                    )
                )
            }
        }

        val name = raceName ?: return null
        return Pair(name, results)
    }

    /**
     * Clears all cached last race results.
     */
    fun clear() {
        val db = dbProvider()
        db.delete("last_race_summary", null, null)
    }
}
