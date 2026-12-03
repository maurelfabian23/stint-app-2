package com.stint.core.database.room

import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.RaceResult
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TyreCompound
import java.time.Instant

internal fun DriverStanding.toEntity(now: Long) = DriverStandingEntity(
    driverId = driverId, position = position, positionText = positionText, points = points, wins = wins,
    permanentNumber = permanentNumber, code = code, givenName = givenName, familyName = familyName,
    nationality = nationality, constructorId = constructorId, constructorName = constructorName,
    poles = poles, headshotUrl = headshotUrl, updatedAt = now
)

internal fun DriverStandingEntity.toDomain() = DriverStanding(
    position = position, positionText = positionText, points = points, wins = wins, driverId = driverId,
    permanentNumber = permanentNumber, code = code, givenName = givenName, familyName = familyName,
    nationality = nationality, constructorId = constructorId, constructorName = constructorName,
    poles = poles, headshotUrl = headshotUrl
)

internal fun ConstructorStanding.toEntity(now: Long) = ConstructorStandingEntity(
    constructorId = constructorId, position = position, positionText = positionText, points = points,
    wins = wins, name = name, nationality = nationality, poles = poles, logoUrl = logoUrl, updatedAt = now
)

internal fun ConstructorStandingEntity.toDomain() = ConstructorStanding(
    position = position, positionText = positionText, points = points, wins = wins,
    constructorId = constructorId, name = name, nationality = nationality, poles = poles, logoUrl = logoUrl
)

internal fun GrandPrix.toEntity(now: Long) = GrandPrixEntity(
    season = season, round = round, raceName = raceName, circuitId = circuitId, circuitName = circuitName,
    locality = locality, country = country, flagUrl = flagUrl, circuitImageUrl = circuitImageUrl,
    raceDate = raceDate, raceTime = raceTime, raceInstantEpochMs = raceInstant?.toEpochMilli(), updatedAt = now
)

internal fun GrandPrix.sessionEntities(): List<GrandPrixSessionEntity> = sessions.mapIndexed { index, s ->
    GrandPrixSessionEntity(
        season = season, round = round, sessionId = s.id, name = s.name, shortName = s.shortName,
        startTimeEpochMs = s.startTime?.toEpochMilli(), isCompleted = s.isCompleted, isLive = s.isLive,
        sortOrder = index
    )
}

internal fun GrandPrixSessionEntity.toDomain() = Session(
    id = sessionId, name = name, shortName = shortName,
    startTime = startTimeEpochMs?.let(Instant::ofEpochMilli), isCompleted = isCompleted, isLive = isLive
)

/** Joins the Grand Prix rows with their sessions (composite key: season + round). */
internal fun joinGrandPrix(
    grandPrix: List<GrandPrixEntity>,
    sessions: List<GrandPrixSessionEntity>
): List<GrandPrix> {
    val byRace = sessions.groupBy { it.season to it.round }
    return grandPrix.map { gp ->
        GrandPrix(
            season = gp.season, round = gp.round, raceName = gp.raceName, circuitId = gp.circuitId,
            circuitName = gp.circuitName, locality = gp.locality, country = gp.country,
            flagUrl = gp.flagUrl, circuitImageUrl = gp.circuitImageUrl, raceDate = gp.raceDate,
            raceTime = gp.raceTime, raceInstant = gp.raceInstantEpochMs?.let(Instant::ofEpochMilli),
            sessions = byRace[gp.season to gp.round].orEmpty().map { it.toDomain() }
        )
    }
}

internal fun RaceResult.toEntity(raceName: String, now: Long) = LastRaceEntity(
    raceName = raceName, position = position, positionText = positionText, points = points, number = number,
    driverId = driverId, code = code, givenName = givenName, familyName = familyName, nationality = nationality,
    constructorId = constructorId, constructorName = constructorName, status = status, time = time,
    fastestLapTime = fastestLapTime, updatedAt = now
)

internal fun LastRaceEntity.toDomain() = RaceResult(
    position = position, positionText = positionText, points = points, number = number, driverId = driverId,
    code = code, givenName = givenName, familyName = familyName, nationality = nationality,
    constructorId = constructorId, constructorName = constructorName, status = status, time = time,
    fastestLapTime = fastestLapTime
)

internal fun SessionResultRow.toEntity(season: String, round: String, sessionId: String, now: Long) =
    SessionResultEntity(
        season = season, round = round, sessionId = sessionId, position = position, driverNumber = driverNumber,
        code = code, driverName = driverName, constructorId = constructorId, constructorName = constructorName,
        timeOrGap = timeOrGap, bestLapTime = bestLapTime, laps = laps, tyreCompound = tyreCompound?.name,
        updatedAt = now, q1 = q1, q2 = q2, q3 = q3, points = points
    )

internal fun SessionResultEntity.toDomain() = SessionResultRow(
    position = position, driverNumber = driverNumber, code = code, driverName = driverName,
    constructorId = constructorId, constructorName = constructorName, timeOrGap = timeOrGap,
    bestLapTime = bestLapTime, laps = laps,
    tyreCompound = tyreCompound?.let { name -> TyreCompound.entries.firstOrNull { it.name == name } },
    q1 = q1, q2 = q2, q3 = q3, points = points
)
