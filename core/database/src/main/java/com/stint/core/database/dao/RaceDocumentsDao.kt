package com.stint.core.database.dao

import com.stint.core.database.room.RaceDocumentEntity
import com.stint.core.database.room.RaceDocumentsRoomDao
import com.stint.core.database.room.StoredLapData
import com.stint.core.database.room.StoredRace
import com.stint.core.database.room.StoredSeason
import com.stint.core.database.room.toDomain
import com.stint.core.database.room.toStored
import com.stint.core.model.PastRace
import com.stint.core.model.RaceLapData
import com.stint.core.model.RaceWeekendSummary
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

    /**
     * The list of finished weekends of a season. [final] marks the list of a season that is over,
     * kept apart from the snapshots of a season in progress.
     */
    fun saveSeason(season: String, weekends: List<RaceWeekendSummary>, final: Boolean) {
        if (weekends.isEmpty()) return
        val document = StoredSeason(weekends.map { it.toStored() })
        save(season, SEASON_ROUND, seasonKind(final), json.encodeToString(StoredSeason.serializer(), document))
    }

    fun getSeason(season: String, final: Boolean): List<RaceWeekendSummary>? =
        read(season, SEASON_ROUND, seasonKind(final)) { stored ->
            json.decodeFromString(StoredSeason.serializer(), stored).weekends.map { it.toDomain() }
        }

    private fun seasonKind(final: Boolean) = if (final) "season_final" else "season"

    private fun save(season: String, round: Int, kind: String, document: String) {
        dao.insert(RaceDocumentEntity(season, round, kind, document, System.currentTimeMillis()))
    }

    /** `null` when nothing is stored, or what is stored can no longer be read (it is only a cache). */
    private fun <T> read(season: String, round: Int, kind: String, decode: (String) -> T): T? =
        dao.get(season, round, kind)?.let { runCatching { decode(it) }.getOrNull() }

    private companion object {
        const val CLASSIFICATION = "classification"
        const val LAPS = "laps"
        /** Season documents don't belong to a round. */
        const val SEASON_ROUND = 0
    }
}
