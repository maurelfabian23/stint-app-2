package com.stint.core.data.repository

import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.core.network.dto.ResultItemDto
import com.stint.core.network.dto.ResultRaceDto

/** Jolpica race results -> domain. Missing values stay empty / `null` / 0, never invented. */
internal fun ResultRaceDto.toPastRace(): PastRace {
    val mapped = Results.map { it.toPastRaceResult() }.sortedBy { it.position }
    return PastRace(
        season = season,
        round = round.toIntOrNull() ?: 0,
        raceName = raceName,
        circuitId = Circuit?.circuitId.orEmpty(),
        circuitName = Circuit?.circuitName.orEmpty(),
        country = Circuit?.Location?.country.orEmpty(),
        locality = Circuit?.Location?.locality.orEmpty(),
        date = date,
        time = time,
        resultsCount = mapped.size,
        results = mapped
    )
}

private fun ResultItemDto.toPastRaceResult(): PastRaceResult = PastRaceResult(
    position = position.toIntOrNull() ?: 0,
    positionText = positionText ?: position,
    points = points?.toFloatOrNull() ?: 0f,
    driverId = Driver.driverId,
    // The number actually raced (the champion may use #1), not only the permanent one.
    permanentNumber = number ?: Driver.permanentNumber.orEmpty(),
    driverCode = Driver.code ?: Driver.familyName.take(3).uppercase(),
    givenName = Driver.givenName,
    familyName = Driver.familyName,
    fullName = "${Driver.givenName} ${Driver.familyName}".trim(),
    constructorId = Constructor?.constructorId.orEmpty(),
    constructorName = Constructor?.name.orEmpty(),
    grid = grid?.toIntOrNull() ?: 0,
    laps = laps?.toIntOrNull() ?: 0,
    status = status.orEmpty(),
    time = Time?.time,
    fastestLapRank = FastestLap?.rank?.toIntOrNull(),
    fastestLapTime = FastestLap?.Time?.time
)
