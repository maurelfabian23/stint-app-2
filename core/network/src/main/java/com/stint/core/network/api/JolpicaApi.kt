package com.stint.core.network.api

import com.stint.core.network.dto.JolpicaConstructorStandingsResponse
import com.stint.core.network.dto.JolpicaDriverStandingsResponse
import com.stint.core.network.dto.JolpicaQualifyingResponse
import com.stint.core.network.dto.JolpicaRaceResponse
import com.stint.core.network.dto.JolpicaResultsResponse
import com.stint.core.network.dto.JolpicaSprintResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

/**
 * Jolpica F1 API (Ergast v1 compatible). Pure transport: every call returns the raw DTO and throws
 * on network/parse errors. Caching, fallbacks and mapping to the domain live in `:core:data`.
 */
class JolpicaApi(private val client: HttpClient) {

    /** Calendar of the current season. */
    suspend fun calendar(): JolpicaRaceResponse =
        client.get("$BASE/current.json") { parameter("limit", 100) }.body()

    suspend fun driverStandings(limit: Int): JolpicaDriverStandingsResponse =
        client.get("$BASE/current/driverStandings.json") { parameter("limit", limit) }.body()

    suspend fun constructorStandings(limit: Int): JolpicaConstructorStandingsResponse =
        client.get("$BASE/current/constructorStandings.json") { parameter("limit", limit) }.body()

    /** Results of the most recent finished race. */
    suspend fun lastRaceResults(): JolpicaResultsResponse =
        client.get("$BASE/current/last/results.json").body()

    /** Pole position (P1 of qualifying) of every round of the current season. */
    suspend fun polePositions(): JolpicaQualifyingResponse =
        client.get("$BASE/current/qualifying/1.json") { parameter("limit", 100) }.body()

    suspend fun qualifying(season: String, round: String): JolpicaQualifyingResponse =
        client.get("$BASE/$season/$round/qualifying.json") { parameter("limit", 50) }.body()

    suspend fun raceResults(season: String, round: String): JolpicaResultsResponse =
        client.get("$BASE/$season/$round/results.json") { parameter("limit", 50) }.body()

    suspend fun sprintResults(season: String, round: String): JolpicaSprintResponse =
        client.get("$BASE/$season/$round/sprint.json") { parameter("limit", 50) }.body()

    private companion object {
        const val BASE = "https://api.jolpi.ca/ergast/f1"
    }
}
