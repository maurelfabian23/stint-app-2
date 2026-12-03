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
import com.stint.core.model.PastRace
import com.stint.core.model.RaceResult
import com.stint.core.model.RaceWeekendSummary
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Runs every call of [delegate] on [dispatcher].
 *
 * The repository reads/writes SQLite synchronously, and ViewModels collect it on the main thread.
 * Without this, every DAO call (and the first `writableDatabase` open) blocks the UI thread.
 * Temporary: Room (phase 4) provides main-safe suspend/Flow DAOs and this decorator goes away.
 */
internal class IoDispatchedF1Repository(
    private val delegate: F1Repository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : F1Repository {

    override fun getHomeDashboardStream(): Flow<Result<HomeDashboardData>> =
        delegate.getHomeDashboardStream().flowOn(dispatcher)

    override fun getDriverStandingsStream(): Flow<Result<List<DriverStanding>>> =
        delegate.getDriverStandingsStream().flowOn(dispatcher)

    override fun getConstructorStandingsStream(): Flow<Result<List<ConstructorStanding>>> =
        delegate.getConstructorStandingsStream().flowOn(dispatcher)

    override fun getSeasonCalendarStream(): Flow<Result<List<GrandPrix>>> =
        delegate.getSeasonCalendarStream().flowOn(dispatcher)

    override suspend fun getDriverStandings(forceRefresh: Boolean): List<DriverStanding> =
        withContext(dispatcher) { delegate.getDriverStandings(forceRefresh) }

    override suspend fun getConstructorStandings(forceRefresh: Boolean): List<ConstructorStanding> =
        withContext(dispatcher) { delegate.getConstructorStandings(forceRefresh) }

    override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix? =
        withContext(dispatcher) { delegate.getNextGrandPrix(forceRefresh) }

    override suspend fun getSeasonCalendar(forceRefresh: Boolean): List<GrandPrix> =
        withContext(dispatcher) { delegate.getSeasonCalendar(forceRefresh) }

    override suspend fun getDriverLeader(): DriverStanding? =
        withContext(dispatcher) { delegate.getDriverLeader() }

    override suspend fun getConstructorLeader(): ConstructorStanding? =
        withContext(dispatcher) { delegate.getConstructorLeader() }

    override suspend fun getLastRaceSummary(forceRefresh: Boolean): Pair<String, List<RaceResult>>? =
        withContext(dispatcher) { delegate.getLastRaceSummary(forceRefresh) }

    override suspend fun getCurrentSeason(): String =
        withContext(dispatcher) { delegate.getCurrentSeason() }

    override suspend fun getPastRaces(season: String?, forceRefresh: Boolean): List<PastRace> =
        withContext(dispatcher) { delegate.getPastRaces(season, forceRefresh) }

    override suspend fun getPastRace(round: Int, season: String?, forceRefresh: Boolean): PastRace? =
        withContext(dispatcher) { delegate.getPastRace(round, season, forceRefresh) }

    override suspend fun getCompletedWeekends(season: String?, forceRefresh: Boolean): List<RaceWeekendSummary> =
        withContext(dispatcher) { delegate.getCompletedWeekends(season, forceRefresh) }

    override suspend fun getRaceClassification(round: Int, season: String?, forceRefresh: Boolean): PastRace? =
        withContext(dispatcher) { delegate.getRaceClassification(round, season, forceRefresh) }

    override suspend fun getCircuitOutline(circuitId: String): CircuitOutline? =
        withContext(dispatcher) { delegate.getCircuitOutline(circuitId) }

    override suspend fun getLapChart(round: Int, season: String?, forceRefresh: Boolean): LapChart? =
        withContext(dispatcher) { delegate.getLapChart(round, season, forceRefresh) }

    override suspend fun getWeekendSessionKeys(grandPrix: GrandPrix): Map<String, Long> =
        withContext(dispatcher) { delegate.getWeekendSessionKeys(grandPrix) }

    override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData =
        withContext(dispatcher) { delegate.getLiveSessionData(sessionKey) }

    override suspend fun getSessionResults(
        grandPrix: GrandPrix,
        session: Session,
        openF1SessionKey: Long?,
        forceRefresh: Boolean
    ): List<SessionResultRow> = withContext(dispatcher) {
        delegate.getSessionResults(grandPrix, session, openF1SessionKey, forceRefresh)
    }

    override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> =
        withContext(dispatcher) { delegate.getSessionResults(sessionKey) }

    override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? =
        withContext(dispatcher) { delegate.getDriverTelemetry(sessionKey, driverNumber) }

    override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> =
        withContext(dispatcher) { delegate.getDriverRadios(sessionKey, driverNumber) }

    override suspend fun getLatestSession(): LiveSessionInfo? =
        withContext(dispatcher) { delegate.getLatestSession() }

    override suspend fun getSessions(countryName: String?, year: Int?): List<LiveSessionInfo> =
        withContext(dispatcher) { delegate.getSessions(countryName, year) }
}
