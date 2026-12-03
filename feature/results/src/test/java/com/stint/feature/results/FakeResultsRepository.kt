package com.stint.feature.results

import com.stint.core.common.result.Result
import com.stint.core.data.repository.F1Repository
import com.stint.core.model.CarTelemetry
import com.stint.core.model.CircuitOutline
import com.stint.core.model.CircuitPoint
import com.stint.core.model.CircuitTransform
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.LapChart
import com.stint.core.model.LapChartDriver
import com.stint.core.model.LiveSessionData
import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.core.model.RaceResult
import com.stint.core.model.RaceWeekendSummary
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Only the two calls of the results tab matter; their behaviour is scripted by each test. */
internal class FakeResultsRepository(
    var weekends: () -> List<RaceWeekendSummary> = { emptyList() },
    var classification: (Int) -> PastRace? = { null },
    var sessionKeys: () -> Map<String, Long> = { mapOf("fp1" to 11L) },
    var sessionRows: (String) -> List<SessionResultRow> = { emptyList() },
    var lapChart: () -> LapChart? = { null }
) : F1Repository {
    var lapChartRequests = 0
    var circuit: CircuitOutline? = null

    override suspend fun getCircuitOutline(circuitId: String) = circuit

    override suspend fun getLapChart(round: Int, season: String?, forceRefresh: Boolean): LapChart? {
        lapChartRequests++
        return lapChart()
    }

    /** "sessionId:openF1Key" of every session asked for. */
    val sessionRequests = mutableListOf<String>()

    override suspend fun getWeekendSessionKeys(grandPrix: GrandPrix) = sessionKeys()
    override suspend fun getSessionResults(
        grandPrix: GrandPrix,
        session: Session,
        openF1SessionKey: Long?,
        forceRefresh: Boolean
    ): List<SessionResultRow> {
        sessionRequests += "${session.id}:$openF1SessionKey"
        return sessionRows(session.id)
    }

    /** Season of every list and classification asked for (`null` = current). */
    val listSeasons = mutableListOf<String?>()
    val classificationSeasons = mutableListOf<String?>()

    override suspend fun getCompletedWeekends(season: String?, forceRefresh: Boolean): List<RaceWeekendSummary> {
        listSeasons += season
        return weekends()
    }

    override suspend fun getRaceClassification(round: Int, season: String?, forceRefresh: Boolean): PastRace? {
        classificationSeasons += season
        return classification(round)
    }

    override fun getHomeDashboardStream(): Flow<Result<HomeDashboardData>> = emptyFlow()
    override fun getDriverStandingsStream(): Flow<Result<List<DriverStanding>>> = emptyFlow()
    override fun getConstructorStandingsStream(): Flow<Result<List<ConstructorStanding>>> = emptyFlow()
    override suspend fun getDriverStandings(forceRefresh: Boolean): List<DriverStanding> = emptyList()
    override suspend fun getConstructorStandings(forceRefresh: Boolean): List<ConstructorStanding> = emptyList()
    override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix? = null
    override suspend fun getSeasonCalendar(forceRefresh: Boolean): List<GrandPrix> = emptyList()
    override fun getSeasonCalendarStream(): Flow<Result<List<GrandPrix>>> = emptyFlow()
    override suspend fun getDriverLeader(): DriverStanding? = null
    override suspend fun getConstructorLeader(): ConstructorStanding? = null
    override suspend fun getLastRaceSummary(forceRefresh: Boolean): Pair<String, List<RaceResult>>? = null
    override suspend fun getCurrentSeason(): String = "2026"
    override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData = error("unused")
    override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> = emptyList()
    override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? = null
    override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> = emptyList()
    override suspend fun getLatestSession() = null
}

internal fun sampleWinner(code: String = "ANT") = PastRaceResult(
    position = 1, positionText = "1", points = 25f, driverId = code.lowercase(), permanentNumber = "12",
    driverCode = code, givenName = "Kimi", familyName = "Antonelli", fullName = "Kimi Antonelli",
    constructorId = "mercedes", constructorName = "Mercedes", grid = 2, laps = 57, status = "Finished",
    time = "1:23:58.209"
)

internal fun weekend(round: Int, winner: PastRaceResult? = sampleWinner()) = RaceWeekendSummary(
    grandPrix = GrandPrix(
        season = "2026", round = round.toString(), raceName = "GP $round", circuitId = "c$round",
        circuitName = "Circuit $round", locality = "Lusail", country = "Qatar", raceDate = "2026-11-29",
        raceTime = null, raceInstant = null,
        sessions = listOf(Session("fp1", "FP1", "FP1", null), Session("race", "Carrera", "Carrera", null))
    ),
    winner = winner
)

internal fun race(round: Int) = PastRace(
    season = "2026", round = round, raceName = "GP $round", circuitId = "c$round",
    circuitName = "Circuit $round", country = "Qatar", locality = "Lusail", date = "2026-11-29",
    results = listOf(sampleWinner())
)

internal fun sessionRow(code: String = "RUS") = SessionResultRow(
    position = 1, driverNumber = 63, code = code, driverName = "George Russell", constructorId = "mercedes",
    constructorName = "Mercedes", timeOrGap = "1:22.400", bestLapTime = "1:22.400", laps = 14
)

internal fun sampleChart() = LapChart(
    totalLaps = 3,
    drivers = listOf(
        LapChartDriver(
            driverId = "antonelli", code = "ANT", number = "12", constructorId = "mercedes",
            constructorName = "Mercedes", grid = 2, startPosition = 2, positions = listOf(2, 1, 1),
            pitLaps = listOf(2), finalPosition = 1, finished = true, status = "Finished"
        ),
        LapChartDriver(
            driverId = "russell", code = "RUS", number = "63", constructorId = "mercedes",
            constructorName = "Mercedes", grid = 1, startPosition = 1, positions = listOf(1, 2, 2),
            pitLaps = emptyList(), finalPosition = 2, finished = true, status = "Finished"
        )
    )
)

internal fun sampleCircuit() = CircuitOutline(
    circuitId = "c22", width = 1000f, height = 700f,
    points = List(16) { i ->
        val angle = i * 2 * Math.PI / 16
        CircuitPoint((500 + 480 * Math.cos(angle)).toFloat(), (350 + 330 * Math.sin(angle)).toFloat())
    },
    sectorStarts = listOf(0, 5, 10), sourceSeason = 2026,
    transform = CircuitTransform(0f, 0f, 0f, 1f)
)
