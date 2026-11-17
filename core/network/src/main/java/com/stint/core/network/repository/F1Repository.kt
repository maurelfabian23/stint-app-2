package com.stint.core.network.repository

import com.stint.core.common.result.Result
import com.stint.core.model.CarTelemetry
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.LiveSessionData
import com.stint.core.model.PastRace
import com.stint.core.model.RaceResult
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import com.stint.core.network.dto.OpenF1PositionDto
import com.stint.core.network.dto.OpenF1SessionDto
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
    suspend fun getLatestOpenF1Session(): OpenF1SessionDto?
    suspend fun getOpenF1Sessions(countryName: String? = null, year: Int? = null): List<OpenF1SessionDto> = emptyList()
    suspend fun getOpenF1Positions(sessionKey: Long): List<OpenF1PositionDto> = emptyList()
}
