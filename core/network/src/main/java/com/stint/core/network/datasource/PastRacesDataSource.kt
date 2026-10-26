package com.stint.core.network.datasource

import com.stint.core.model.PastRace

/**
 * Data source interface to retrieve past completed races.
 */
interface PastRacesDataSource {
    suspend fun getPastRaces(season: String = "2026", forceRefresh: Boolean = false): List<PastRace>
    suspend fun getPastRaceByRound(round: Int, season: String = "2026", forceRefresh: Boolean = false): PastRace?
}
