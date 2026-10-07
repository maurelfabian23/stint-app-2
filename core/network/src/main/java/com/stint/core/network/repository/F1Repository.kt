package com.stint.core.network.repository

import com.stint.core.common.result.Result
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.RaceResult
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

    companion object {
        fun create(): F1Repository = F1RepositoryImpl()
    }
}
