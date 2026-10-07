package com.stint.core.database.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

@Serializable
internal data class SessionEntity(
    val id: String,
    val name: String,
    val shortName: String,
    val startTimeEpochMs: Long? = null,
    val isCompleted: Boolean = false,
    val isLive: Boolean = false
)

class GrandPrixDao(
    private val dbProvider: () -> SQLiteDatabase
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    /**
     * Inserts or replaces all Grand Prix records in an atomic transaction.
     */
    fun insertAll(races: List<GrandPrix>) {
        if (races.isEmpty()) return
        val db = dbProvider()
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.delete("grand_prix", null, null)
            for (gp in races) {
                val sessionsEntities = gp.sessions.map { s ->
                    SessionEntity(
                        id = s.id,
                        name = s.name,
                        shortName = s.shortName,
                        startTimeEpochMs = s.startTime?.toEpochMilli(),
                        isCompleted = s.isCompleted,
                        isLive = s.isLive
                    )
                }
                val sessionsJson = json.encodeToString(sessionsEntities)

                val values = ContentValues().apply {
                    put("season", gp.season)
                    put("round", gp.round)
                    put("race_name", gp.raceName)
                    put("circuit_id", gp.circuitId)
                    put("circuit_name", gp.circuitName)
                    put("locality", gp.locality)
                    put("country", gp.country)
                    put("flag_url", gp.flagUrl)
                    put("circuit_image_url", gp.circuitImageUrl)
                    put("race_date", gp.raceDate)
                    put("race_time", gp.raceTime)
                    put("race_instant_epoch", gp.raceInstant?.toEpochMilli())
                    put("sessions_json", sessionsJson)
                    put("updated_at", now)
                }
                db.insertWithOnConflict("grand_prix", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Retrieves all Grand Prix records sorted by race_date ascending.
     */
    fun getAll(): List<GrandPrix> {
        val db = dbProvider()
        val list = mutableListOf<GrandPrix>()
        val cursor = db.query(
            "grand_prix",
            null,
            null,
            null,
            null,
            null,
            "race_date ASC, CAST(round AS INTEGER) ASC"
        )
        cursor.use {
            val idxSeason = it.getColumnIndexOrThrow("season")
            val idxRound = it.getColumnIndexOrThrow("round")
            val idxRaceName = it.getColumnIndexOrThrow("race_name")
            val idxCircuitId = it.getColumnIndexOrThrow("circuit_id")
            val idxCircuitName = it.getColumnIndexOrThrow("circuit_name")
            val idxLocality = it.getColumnIndexOrThrow("locality")
            val idxCountry = it.getColumnIndexOrThrow("country")
            val idxFlagUrl = it.getColumnIndexOrThrow("flag_url")
            val idxCircuitImageUrl = it.getColumnIndexOrThrow("circuit_image_url")
            val idxRaceDate = it.getColumnIndexOrThrow("race_date")
            val idxRaceTime = it.getColumnIndexOrThrow("race_time")
            val idxRaceInstantEpoch = it.getColumnIndexOrThrow("race_instant_epoch")
            val idxSessionsJson = it.getColumnIndexOrThrow("sessions_json")

            while (it.moveToNext()) {
                val sessionsJsonStr = it.getString(idxSessionsJson)
                val sessions = try {
                    val entities = json.decodeFromString<List<SessionEntity>>(sessionsJsonStr)
                    entities.map { entity ->
                        Session(
                            id = entity.id,
                            name = entity.name,
                            shortName = entity.shortName,
                            startTime = entity.startTimeEpochMs?.let { ms -> Instant.ofEpochMilli(ms) },
                            isCompleted = entity.isCompleted,
                            isLive = entity.isLive
                        )
                    }
                } catch (e: Exception) {
                    emptyList()
                }

                val raceInstant = if (!it.isNull(idxRaceInstantEpoch)) {
                    Instant.ofEpochMilli(it.getLong(idxRaceInstantEpoch))
                } else null

                list.add(
                    GrandPrix(
                        season = it.getString(idxSeason),
                        round = it.getString(idxRound),
                        raceName = it.getString(idxRaceName),
                        circuitId = it.getString(idxCircuitId),
                        circuitName = it.getString(idxCircuitName),
                        locality = it.getString(idxLocality),
                        country = it.getString(idxCountry),
                        flagUrl = if (it.isNull(idxFlagUrl)) null else it.getString(idxFlagUrl),
                        circuitImageUrl = if (it.isNull(idxCircuitImageUrl)) null else it.getString(idxCircuitImageUrl),
                        raceDate = it.getString(idxRaceDate),
                        raceTime = if (it.isNull(idxRaceTime)) null else it.getString(idxRaceTime),
                        raceInstant = raceInstant,
                        sessions = sessions
                    )
                )
            }
        }
        return list
    }

    /**
     * Clears all Grand Prix records.
     */
    fun clear() {
        val db = dbProvider()
        db.delete("grand_prix", null, null)
    }
}
