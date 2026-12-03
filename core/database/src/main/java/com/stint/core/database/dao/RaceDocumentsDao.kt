package com.stint.core.database.dao

import com.stint.core.database.room.RaceDocumentEntity
import com.stint.core.database.room.RaceDocumentsRoomDao
import com.stint.core.database.room.StoredLapData
import com.stint.core.database.room.StoredRace
import com.stint.core.database.room.toDomain
import com.stint.core.database.room.toStored
import com.stint.core.model.PastRace
import com.stint.core.model.RaceLapData
import kotlinx.serialization.json.Json

/** Offline copy of what the API said about a finished race (Room underneath). */
class RaceDocumentsDao internal constructor(private val dao: RaceDocumentsRoomDao) {

    private val json = Json { ignoreUnknownKeys = true }

    fun saveClassification(race: PastRace) {
        if (race.results.isEmpty()) return
        save(race.season, race.round, CLASSIFICATION, json.encodeToString(StoredRace.serializer(), race.toStored()))
    }

    fun getClassification(season: String, round: Int): PastRace? =
        read(season, round, CLASSIFICATION) { json.decodeFromString(StoredRace.serializer(), it).toDomain() }

    fun saveLapData(season: String, round: Int, laps: RaceLapData) {
        if (laps.positions.isEmpty()) return
        save(season, round, LAPS, json.encodeToString(StoredLapData.serializer(), laps.toStored()))
    }

    fun getLapData(season: String, round: Int): RaceLapData? =
        read(season, round, LAPS) { json.decodeFromString(StoredLapData.serializer(), it).toDomain() }

    private fun save(season: String, round: Int, kind: String, document: String) {
        dao.insert(RaceDocumentEntity(season, round, kind, document, System.currentTimeMillis()))
    }

    /** `null` when nothing is stored, or what is stored can no longer be read (it is only a cache). */
    private fun <T> read(season: String, round: Int, kind: String, decode: (String) -> T): T? =
        dao.get(season, round, kind)?.let { runCatching { decode(it) }.getOrNull() }

    private companion object {
        const val CLASSIFICATION = "classification"
        const val LAPS = "laps"
    }
}
