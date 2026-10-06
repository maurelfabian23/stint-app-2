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
    suspend fun getDriverStandings(): List<DriverStanding>
    suspend fun getConstructorStandings(): List<ConstructorStanding>
    suspend fun getNextGrandPrix(): GrandPrix?
    suspend fun getDriverLeader(): DriverStanding?
    suspend fun getConstructorLeader(): ConstructorStanding?
    suspend fun getLastRaceSummary(): Pair<String, List<RaceResult>>?

    companion object {
        fun create(): F1Repository = F1RepositoryImpl()
    }
}

