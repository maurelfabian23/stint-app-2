package com.stint.core.network.api

import com.stint.core.network.dto.JolpicaConstructorStandingsResponse
import com.stint.core.network.dto.JolpicaDriverStandingsResponse
import com.stint.core.network.dto.JolpicaLapsResponse
import com.stint.core.network.dto.JolpicaPitStopsResponse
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
class JolpicaApi(
    private val client: HttpClient,
    private val limiter: RateLimiter = RateLimiter(RateLimiter.JOLPICA_INTERVAL_MS)
) {

    /** Calendar of the current season. */
    suspend fun calendar(): JolpicaRaceResponse = limiter.limited {
        client.get("$BASE/current.json") { parameter("limit", 100) }.body()
    }

    /** Calendar of any [season]. */
    suspend fun seasonCalendar(season: String): JolpicaRaceResponse = limiter.limited {
        client.get("$BASE/$season.json") { parameter("limit", 100) }.body()
    }

    suspend fun driverStandings(limit: Int): JolpicaDriverStandingsResponse = limiter.limited {
        client.get("$BASE/current/driverStandings.json") { parameter("limit", limit) }.body()
    }

    suspend fun constructorStandings(limit: Int): JolpicaConstructorStandingsResponse = limiter.limited {
        client.get("$BASE/current/constructorStandings.json") { parameter("limit", limit) }.body()
    }

    /** Results of the most recent finished race. */
    suspend fun lastRaceResults(): JolpicaResultsResponse = limiter.limited { client.get("$BASE/current/last/results.json").body() }

    /** Lap-by-lap positions. The server caps pages at [PAGE_SIZE] timings (a race has ~1200). */
    suspend fun laps(season: String, round: String, offset: Int): JolpicaLapsResponse = limiter.limited {
        client.get("$BASE/$season/$round/laps.json") {
            parameter("limit", PAGE_SIZE)
            parameter("offset", offset)
        }.body()
    }

    suspend fun pitStops(season: String, round: String, offset: Int): JolpicaPitStopsResponse = limiter.limited {
        client.get("$BASE/$season/$round/pitstops.json") {
            parameter("limit", PAGE_SIZE)
            parameter("offset", offset)
        }.body()
    }

    /** Winner (P1 of the race) of every finished round of [season], in a single request. */
    suspend fun seasonWinners(season: String): JolpicaResultsResponse = limiter.limited {
        client.get("$BASE/$season/results/1.json") { parameter("limit", 100) }.body()
    }

    /** Pole position (P1 of qualifying) of every round of the current season. */
    suspend fun polePositions(): JolpicaQualifyingResponse = limiter.limited {
        client.get("$BASE/current/qualifying/1.json") { parameter("limit", 100) }.body()
    }

    suspend fun qualifying(season: String, round: String): JolpicaQualifyingResponse = limiter.limited {
        client.get("$BASE/$season/$round/qualifying.json") { parameter("limit", 50) }.body()
    }

    suspend fun raceResults(season: String, round: String): JolpicaResultsResponse = limiter.limited {
        client.get("$BASE/$season/$round/results.json") { parameter("limit", 50) }.body()
    }

    suspend fun sprintResults(season: String, round: String): JolpicaSprintResponse = limiter.limited {
        client.get("$BASE/$season/$round/sprint.json") { parameter("limit", 50) }.body()
    }

    companion object {
        const val PAGE_SIZE = 100
        private const val BASE = "https://api.jolpi.ca/ergast/f1"
    }
}
