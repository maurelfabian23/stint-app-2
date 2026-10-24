package com.stint.core.database.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TyreCompound

class SessionResultsDao(
    private val dbProvider: () -> SQLiteDatabase
) {

    /**
     * Saves or replaces session results atomically for a specific grand prix and session.
     */
    fun saveSessionResults(
        season: String,
        round: String,
        sessionId: String,
        results: List<SessionResultRow>
    ) {
        if (results.isEmpty()) return
        val db = dbProvider()
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.delete(
                "session_results",
                "season = ? AND round = ? AND session_id = ?",
                arrayOf(season, round, sessionId)
            )
            for (row in results) {
                val values = ContentValues().apply {
                    put("season", season)
                    put("round", round)
                    put("session_id", sessionId)
                    put("position", row.position)
                    put("driver_number", row.driverNumber)
                    put("code", row.code)
                    put("driver_name", row.driverName)
                    put("constructor_id", row.constructorId)
                    put("constructor_name", row.constructorName)
                    put("time_or_gap", row.timeOrGap)
                    put("best_lap_time", row.bestLapTime)
                    put("laps", row.laps)
                    put("tyre_compound", row.tyreCompound?.name)
                    put("updated_at", now)
                }
                db.insertWithOnConflict("session_results", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Retrieves session results for a given grand prix round and session, ordered by position ascending.
     */
    fun getSessionResults(
        season: String,
        round: String,
        sessionId: String
    ): List<SessionResultRow> {
        val db = dbProvider()
        val results = mutableListOf<SessionResultRow>()

        val cursor = db.query(
            "session_results",
            null,
            "season = ? AND round = ? AND session_id = ?",
            arrayOf(season, round, sessionId),
            null,
            null,
            "position ASC"
        )
        cursor.use {
            val idxPosition = it.getColumnIndexOrThrow("position")
            val idxDriverNumber = it.getColumnIndexOrThrow("driver_number")
            val idxCode = it.getColumnIndexOrThrow("code")
            val idxDriverName = it.getColumnIndexOrThrow("driver_name")
            val idxConstructorId = it.getColumnIndexOrThrow("constructor_id")
            val idxConstructorName = it.getColumnIndexOrThrow("constructor_name")
            val idxTimeOrGap = it.getColumnIndexOrThrow("time_or_gap")
            val idxBestLapTime = it.getColumnIndexOrThrow("best_lap_time")
            val idxLaps = it.getColumnIndexOrThrow("laps")
            val idxTyreCompound = it.getColumnIndexOrThrow("tyre_compound")

            while (it.moveToNext()) {
                val compoundStr = if (it.isNull(idxTyreCompound)) null else it.getString(idxTyreCompound)
                val compound = compoundStr?.let { str ->
                    try { TyreCompound.valueOf(str) } catch (e: Exception) { null }
                }
                results.add(
                    SessionResultRow(
                        position = it.getInt(idxPosition),
                        driverNumber = it.getInt(idxDriverNumber),
                        code = it.getString(idxCode),
                        driverName = it.getString(idxDriverName),
                        constructorId = it.getString(idxConstructorId),
                        constructorName = it.getString(idxConstructorName),
                        timeOrGap = it.getString(idxTimeOrGap),
                        bestLapTime = if (it.isNull(idxBestLapTime)) null else it.getString(idxBestLapTime),
                        laps = it.getInt(idxLaps),
                        tyreCompound = compound
                    )
                )
            }
        }
        return results
    }

    /**
     * Clears cached session results.
     */
    fun clear(season: String? = null, round: String? = null, sessionId: String? = null) {
        val db = dbProvider()
        if (season != null && round != null && sessionId != null) {
            db.delete(
                "session_results",
                "season = ? AND round = ? AND session_id = ?",
                arrayOf(season, round, sessionId)
            )
        } else {
            db.delete("session_results", null, null)
        }
    }
}
