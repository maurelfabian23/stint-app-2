package com.stint.core.database.room

import com.stint.core.model.GrandPrix
import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.core.model.RaceLapData
import com.stint.core.model.RaceWeekendSummary
import com.stint.core.model.Session
import kotlinx.serialization.Serializable
import java.time.Instant

// JSON shape of `race_documents`. Separate from the domain models, which stay free of serialization.

@Serializable
internal data class StoredRace(
    val season: String,
    val round: Int,
    val raceName: String,
    val circuitId: String,
    val circuitName: String,
    val country: String,
    val locality: String,
    val date: String,
    val time: String? = null,
    val results: List<StoredResult>
)

@Serializable
internal data class StoredResult(
    val position: Int,
    val positionText: String,
    val points: Float,
    val driverId: String,
    val permanentNumber: String,
    val driverCode: String,
    val givenName: String,
    val familyName: String,
    val fullName: String,
    val constructorId: String,
    val constructorName: String,
    val grid: Int,
    val laps: Int,
    val status: String,
    val time: String? = null,
    val fastestLapRank: Int? = null,
    val fastestLapTime: String? = null
)

@Serializable
internal data class StoredSeason(val weekends: List<StoredWeekend>)

@Serializable
internal data class StoredWeekend(val grandPrix: StoredGrandPrix, val winner: StoredResult? = null)

@Serializable
internal data class StoredGrandPrix(
    val season: String,
    val round: String,
    val raceName: String,
    val circuitId: String,
    val circuitName: String,
    val locality: String,
    val country: String,
    val raceDate: String,
    val raceTime: String? = null,
    val raceInstant: String? = null,
    val sessions: List<StoredSession> = emptyList()
)

@Serializable
internal data class StoredSession(val id: String, val name: String, val shortName: String, val startTime: String? = null)

@Serializable
internal data class StoredLapData(
    val positions: Map<String, List<Int>>,
    val pitLaps: Map<String, List<Int>>
)

internal fun PastRaceResult.toStored() = StoredResult(
    position = position, positionText = positionText, points = points, driverId = driverId,
    permanentNumber = permanentNumber, driverCode = driverCode, givenName = givenName, familyName = familyName,
    fullName = fullName, constructorId = constructorId, constructorName = constructorName, grid = grid,
    laps = laps, status = status, time = time, fastestLapRank = fastestLapRank, fastestLapTime = fastestLapTime
)

internal fun StoredResult.toDomain() = PastRaceResult(
    position = position, positionText = positionText, points = points, driverId = driverId,
    permanentNumber = permanentNumber, driverCode = driverCode, givenName = givenName, familyName = familyName,
    fullName = fullName, constructorId = constructorId, constructorName = constructorName, grid = grid,
    laps = laps, status = status, time = time, fastestLapRank = fastestLapRank, fastestLapTime = fastestLapTime
)

internal fun PastRace.toStored() = StoredRace(
    season = season, round = round, raceName = raceName, circuitId = circuitId, circuitName = circuitName,
    country = country, locality = locality, date = date, time = time, results = results.map { it.toStored() }
)

internal fun StoredRace.toDomain() = PastRace(
    season = season, round = round, raceName = raceName, circuitId = circuitId, circuitName = circuitName,
    country = country, locality = locality, date = date, time = time, resultsCount = results.size,
    results = results.map { it.toDomain() }
)

internal fun RaceWeekendSummary.toStored() = StoredWeekend(
    grandPrix = with(grandPrix) {
        StoredGrandPrix(
            season = season, round = round, raceName = raceName, circuitId = circuitId, circuitName = circuitName,
            locality = locality, country = country, raceDate = raceDate, raceTime = raceTime,
            raceInstant = raceInstant?.toString(),
            sessions = sessions.map { StoredSession(it.id, it.name, it.shortName, it.startTime?.toString()) }
        )
    },
    winner = winner?.toStored()
)

internal fun StoredWeekend.toDomain() = RaceWeekendSummary(
    grandPrix = with(grandPrix) {
        GrandPrix(
            season = season, round = round, raceName = raceName, circuitId = circuitId, circuitName = circuitName,
            locality = locality, country = country, raceDate = raceDate, raceTime = raceTime,
            raceInstant = raceInstant?.let(Instant::parse),
            sessions = sessions.map { Session(it.id, it.name, it.shortName, it.startTime?.let(Instant::parse)) }
        )
    },
    winner = winner?.toDomain()
)

internal fun RaceLapData.toStored() = StoredLapData(positions, pitLaps)

internal fun StoredLapData.toDomain() = RaceLapData(positions, pitLaps)
