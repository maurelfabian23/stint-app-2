package com.stint.core.model

/**
 * Domain model representing a completed Grand Prix race from a past round.
 */
data class PastRace(
    val season: String,
    val round: Int,
    val raceName: String,
    val circuitId: String,
    val circuitName: String,
    val country: String,
    val locality: String,
    val date: String,
    val time: String? = null,
    val resultsCount: Int = 0,
    val results: List<PastRaceResult> = emptyList()
) {
    val winner: PastRaceResult? get() = results.firstOrNull { it.position == 1 } ?: results.firstOrNull()
    val podium: List<PastRaceResult> get() = results.filter { it.position in 1..3 }.sortedBy { it.position }.ifEmpty { results.take(3) }
    val fastestLap: PastRaceResult? get() = results.firstOrNull { it.fastestLapRank == 1 } ?: results.filter { !it.fastestLapTime.isNullOrBlank() }.minByOrNull { it.fastestLapTime ?: "99:99.999" }
}

/**
 * Domain model representing a driver's individual classification result in a completed race.
 */
data class PastRaceResult(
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
) {
    val didNotStart: Boolean
        get() = positionText == "W" || status.equals("Did not start", ignoreCase = true) ||
            status.contains("DNS", ignoreCase = true)

    val positionsGained: Int get() = if (grid > 0 && position > 0 && !didNotStart) grid - position else 0

    fun toRaceResult(): RaceResult = RaceResult(
        position = position,
        positionText = positionText,
        points = points,
        number = permanentNumber,
        driverId = driverId,
        code = driverCode,
        givenName = givenName,
        familyName = familyName,
        nationality = "",
        constructorId = constructorId,
        constructorName = constructorName,
        status = status,
        time = time,
        fastestLapTime = fastestLapTime
    )

    fun toSessionResultRow(): SessionResultRow = SessionResultRow(
        position = position,
        driverNumber = permanentNumber.toIntOrNull() ?: position,
        code = driverCode,
        driverName = fullName.ifBlank { "$givenName $familyName".trim() },
        constructorId = constructorId,
        constructorName = constructorName,
        timeOrGap = time ?: status,
        bestLapTime = fastestLapTime,
        laps = laps,
        tyreCompound = null,
        points = points
    )
}
