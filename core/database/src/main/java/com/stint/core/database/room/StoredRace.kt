package com.stint.core.database.room

import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.core.model.RaceLapData
import kotlinx.serialization.Serializable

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
internal data class StoredLapData(
    val positions: Map<String, List<Int>>,
    val pitLaps: Map<String, List<Int>>
)

internal fun PastRace.toStored() = StoredRace(
    season = season, round = round, raceName = raceName, circuitId = circuitId, circuitName = circuitName,
    country = country, locality = locality, date = date, time = time,
    results = results.map { r ->
        StoredResult(
            position = r.position, positionText = r.positionText, points = r.points, driverId = r.driverId,
            permanentNumber = r.permanentNumber, driverCode = r.driverCode, givenName = r.givenName,
            familyName = r.familyName, fullName = r.fullName, constructorId = r.constructorId,
            constructorName = r.constructorName, grid = r.grid, laps = r.laps, status = r.status, time = r.time,
            fastestLapRank = r.fastestLapRank, fastestLapTime = r.fastestLapTime
        )
    }
)

internal fun StoredRace.toDomain() = PastRace(
    season = season, round = round, raceName = raceName, circuitId = circuitId, circuitName = circuitName,
    country = country, locality = locality, date = date, time = time, resultsCount = results.size,
    results = results.map { r ->
        PastRaceResult(
            position = r.position, positionText = r.positionText, points = r.points, driverId = r.driverId,
            permanentNumber = r.permanentNumber, driverCode = r.driverCode, givenName = r.givenName,
            familyName = r.familyName, fullName = r.fullName, constructorId = r.constructorId,
            constructorName = r.constructorName, grid = r.grid, laps = r.laps, status = r.status, time = r.time,
            fastestLapRank = r.fastestLapRank, fastestLapTime = r.fastestLapTime
        )
    }
)

internal fun RaceLapData.toStored() = StoredLapData(positions, pitLaps)

internal fun StoredLapData.toDomain() = RaceLapData(positions, pitLaps)
