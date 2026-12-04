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
import kotlinx.coroutines.flow.Flow

interface F1Repository {
    fun getHomeDashboardStream(): Flow<Result<HomeDashboardData>>
    fun getDriverStandingsStream(): Flow<Result<List<DriverStanding>>>
    fun getConstructorStandingsStream(): Flow<Result<List<ConstructorStanding>>>
    suspend fun getDriverStandings(forceRefresh: Boolean = false): List<DriverStanding>
    suspend fun getConstructorStandings(forceRefresh: Boolean = false): List<ConstructorStanding>
    suspend fun getNextGrandPrix(forceRefresh: Boolean = false): GrandPrix?
    suspend fun getSeasonCalendar(forceRefresh: Boolean = false): List<GrandPrix>
    fun getSeasonCalendarStream(): Flow<Result<List<GrandPrix>>>
    suspend fun getDriverLeader(): DriverStanding?
    suspend fun getConstructorLeader(): ConstructorStanding?
    suspend fun getLastRaceSummary(forceRefresh: Boolean = false): Pair<String, List<RaceResult>>?
    /** Season of the current calendar (e.g. "2026"). Derived from the API, never hardcoded. */
    suspend fun getCurrentSeason(): String

    /** Completed races of [season] (`null` = the current season). */
    suspend fun getPastRaces(season: String? = null, forceRefresh: Boolean = false): List<PastRace> = emptyList()
    suspend fun getPastRace(round: Int, season: String? = null, forceRefresh: Boolean = false): PastRace? = null

    /**
     * Grands Prix of [season] (`null` = the current one) whose race has already started, most recent
     * first. Without network it serves the stored list; throws when there is none. With
     * [forceRefresh] a Jolpica failure always throws, so the caller keeps what it already shows.
     */
    suspend fun getCompletedWeekends(season: String? = null, forceRefresh: Boolean = false): List<RaceWeekendSummary> =
        emptyList()

    /** Full race classification of one round; `null` when there are no official results (yet). */
    suspend fun getRaceClassification(round: Int, season: String? = null, forceRefresh: Boolean = false): PastRace? = null

    /** Outline bundled with the app; `null` when there is none for this circuit. */
    suspend fun getCircuitOutline(circuitId: String): CircuitOutline? = null

    /** Lap-by-lap positions of a race; `null` when none have been published. */
    suspend fun getLapChart(round: Int, season: String? = null, forceRefresh: Boolean = false): LapChart? = null

    /**
     * OpenF1 session key of each session of [grandPrix], by calendar session id; sessions OpenF1
     * does not list are absent. Throws when OpenF1 cannot be asked.
     */
    suspend fun getWeekendSessionKeys(grandPrix: GrandPrix): Map<String, Long> = emptyMap()

    suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData
    suspend fun getSessionResults(
        grandPrix: GrandPrix,
        session: Session,
        openF1SessionKey: Long? = null,
        forceRefresh: Boolean = false
    ): List<SessionResultRow> = getSessionResults(openF1SessionKey ?: 0L)
    suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow>
    suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry?
    suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip>
    suspend fun getLatestSession(): LiveSessionInfo?
    suspend fun getSessions(countryName: String? = null, year: Int? = null): List<LiveSessionInfo> = emptyList()
}
