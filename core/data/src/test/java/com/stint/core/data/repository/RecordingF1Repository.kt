package com.stint.core.data.repository

import com.stint.core.common.result.Result
import com.stint.core.model.CarTelemetry
import com.stint.core.model.CircuitOutline
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.LapChart
import com.stint.core.model.LiveSessionData
import com.stint.core.model.LiveSessionInfo
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.PastRace
import com.stint.core.model.RaceResult
import com.stint.core.model.RaceWeekendSummary
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Test double for [F1Repository]: every method records `name -> thread it ran on` in [calls] and
 * returns a canned value, so a decorator can be checked for delegation and for the thread it uses.
 */
internal class RecordingF1Repository : F1Repository {

    val calls = CopyOnWriteArrayList<Pair<String, String>>()

    var liveData: LiveSessionData = liveSessionData(sessionKey = 1L, name = "Fallback")
    var liveDataError: Throwable? = null
    var telemetry: CarTelemetry? = null
    var radios: List<TeamRadioClip> = emptyList()
    var results: List<SessionResultRow> = emptyList()

    private fun record(name: String) {
        calls += name to Thread.currentThread().name
    }

    private fun <T> stream(name: String, value: T): Flow<Result<T>> = flow {
        record(name)
        emit(Result.Success(value))
    }

    override fun getHomeDashboardStream(): Flow<Result<HomeDashboardData>> = stream(
        "getHomeDashboardStream",
        HomeDashboardData(
            nextGp = null,
            activeOrNextSession = null,
            targetSessionTime = null,
            driverLeader = null,
            constructorLeader = null,
            lastRaceName = null,
            lastRaceWinner = null
        )
    )

    override fun getDriverStandingsStream(): Flow<Result<List<DriverStanding>>> =
        stream("getDriverStandingsStream", emptyList())

    override fun getConstructorStandingsStream(): Flow<Result<List<ConstructorStanding>>> =
        stream("getConstructorStandingsStream", emptyList())

    override fun getSeasonCalendarStream(): Flow<Result<List<GrandPrix>>> =
        stream("getSeasonCalendarStream", emptyList())

    override suspend fun getDriverStandings(forceRefresh: Boolean): List<DriverStanding> {
        record("getDriverStandings:$forceRefresh")
        return emptyList()
    }

    override suspend fun getConstructorStandings(forceRefresh: Boolean): List<ConstructorStanding> {
        record("getConstructorStandings:$forceRefresh")
        return emptyList()
    }

    override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix? {
        record("getNextGrandPrix:$forceRefresh")
        return null
    }

    override suspend fun getSeasonCalendar(forceRefresh: Boolean): List<GrandPrix> {
        record("getSeasonCalendar:$forceRefresh")
        return emptyList()
    }

    override suspend fun getDriverLeader(): DriverStanding? {
        record("getDriverLeader")
        return null
    }

    override suspend fun getConstructorLeader(): ConstructorStanding? {
        record("getConstructorLeader")
        return null
    }

    override suspend fun getLastRaceSummary(forceRefresh: Boolean): Pair<String, List<RaceResult>>? {
        record("getLastRaceSummary:$forceRefresh")
        return "Monaco" to emptyList()
    }

    override suspend fun getCurrentSeason(): String {
        record("getCurrentSeason")
        return "2026"
    }

    override suspend fun getPastRaces(season: String?, forceRefresh: Boolean): List<PastRace> {
        record("getPastRaces:$season:$forceRefresh")
        return emptyList()
    }

    override suspend fun getPastRace(round: Int, season: String?, forceRefresh: Boolean): PastRace? {
        record("getPastRace:$round:$season:$forceRefresh")
        return null
    }

    override suspend fun getCompletedWeekends(season: String?, forceRefresh: Boolean): List<RaceWeekendSummary> {
        record("getCompletedWeekends:$season:$forceRefresh")
        return emptyList()
    }

    override suspend fun getRaceClassification(round: Int, season: String?, forceRefresh: Boolean): PastRace? {
        record("getRaceClassification:$round:$season:$forceRefresh")
        return null
    }

    override suspend fun getCircuitOutline(circuitId: String): CircuitOutline? {
        record("getCircuitOutline:$circuitId")
        return null
    }

    override suspend fun getLapChart(round: Int, season: String?, forceRefresh: Boolean): LapChart? {
        record("getLapChart:$round:$season:$forceRefresh")
        return null
    }

    override suspend fun getWeekendSessionKeys(grandPrix: GrandPrix): Map<String, Long> {
        record("getWeekendSessionKeys:${grandPrix.round}")
        return emptyMap()
    }

    override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData {
        record("getLiveSessionData:$sessionKey")
        liveDataError?.let { throw it }
        return liveData
    }

    override suspend fun getSessionResults(
        grandPrix: GrandPrix,
        session: Session,
        openF1SessionKey: Long?,
        forceRefresh: Boolean
    ): List<SessionResultRow> {
        record("getSessionResults:${grandPrix.round}:${session.id}:$openF1SessionKey:$forceRefresh")
        return results
    }

    override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> {
        record("getSessionResults:$sessionKey")
        return results
    }

    override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? {
        record("getDriverTelemetry:$sessionKey:$driverNumber")
        return telemetry
    }

    override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> {
        record("getDriverRadios:$sessionKey:$driverNumber")
        return radios
    }

    override suspend fun getLatestSession(): LiveSessionInfo? {
        record("getLatestSession")
        return LiveSessionInfo(sessionKey = 9L, name = "Race", type = "Race", dateStart = null, dateEnd = null, isCancelled = false)
    }

    override suspend fun getSessions(countryName: String?, year: Int?): List<LiveSessionInfo> {
        record("getSessions:$countryName:$year")
        return emptyList()
    }

    fun callNames(): List<String> = calls.map { it.first }

    companion object {
        fun liveSessionData(sessionKey: Long, name: String) = LiveSessionData(
            sessionKey = sessionKey,
            sessionName = name,
            raceStatus = LiveTimingStatus.GREEN,
            lapOrTimeString = "",
            weather = null,
            drivers = emptyList(),
            carPositions = emptyMap(),
            raceControl = emptyList()
        )
    }
}
