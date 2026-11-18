package com.stint.core.data.repository

import com.stint.core.model.PastRace
import com.stint.core.network.datasource.PastRacesDataSource
import com.stint.core.network.api.JolpicaApi
import com.stint.core.network.api.OpenF1Api
import com.stint.core.network.client.RetryPolicy
import com.stint.core.network.client.StintHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.Year
import java.time.ZoneOffset

/** The season is derived from the API, never a constant: the app must keep working in 2027. */
class CurrentSeasonTest {

    private class RecordingPastRaces(private val bySeason: Map<String, List<PastRace>> = emptyMap()) : PastRacesDataSource {
        val requestedSeasons = mutableListOf<String>()
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean): List<PastRace> {
            requestedSeasons += season
            return bySeason[season].orEmpty()
        }
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean): PastRace? {
            requestedSeasons += season
            return null
        }
    }

    private fun repo(pastRaces: PastRacesDataSource, handler: (String) -> Pair<HttpStatusCode, String>): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val (status, body) = handler(request.url.toString())
            respond(body, status, headersOf(HttpHeaders.ContentType, if (status == HttpStatusCode.OK) "application/json" else "text/plain"))
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        return F1RepositoryImpl(JolpicaApi(client), OpenF1Api(client), databaseProvider = { null }, pastRacesDataSource = pastRaces)
    }

    private fun calendar(season: String) = """
        {"MRData":{"RaceTable":{"season":"$season","Races":[
          {"season":"$season","round":"1","raceName":"Opening GP","date":"$season-03-15","time":"05:00:00Z",
           "Circuit":{"circuitId":"albert_park","circuitName":"Albert Park","Location":{"locality":"Melbourne","country":"Australia"}}}
        ]}}}
    """.trimIndent()

    @Test
    fun currentSeason_comesFromTheCalendar_notFromAConstantOrTheClock() = runBlocking {
        val repo = repo(RecordingPastRaces()) { HttpStatusCode.OK to calendar("2031") }
        assertEquals("2031", repo.getCurrentSeason())
    }

    @Test
    fun currentSeason_fallsBackToTheDeviceYear_whenTheCalendarIsUnavailable() = runBlocking {
        val repo = repo(RecordingPastRaces()) { HttpStatusCode.TooManyRequests to "slow down" }
        assertEquals(Year.now(ZoneOffset.UTC).toString(), repo.getCurrentSeason())
    }

    @Test
    fun pastRaces_withoutSeason_asksForTheCurrentSeason() = runBlocking {
        val source = RecordingPastRaces()
        repo(source) { HttpStatusCode.OK to calendar("2031") }.getPastRaces()
        assertEquals(listOf("2031"), source.requestedSeasons)
    }

    @Test
    fun pastRaces_explicitSeasonIsRespected() = runBlocking {
        val source = RecordingPastRaces()
        repo(source) { HttpStatusCode.OK to calendar("2031") }.getPastRaces(season = "2024")
        assertEquals(listOf("2024"), source.requestedSeasons)
    }

    @Test
    fun lastRace_isTheMostRecentOne_evenIfItBelongsToThePreviousSeason() = runBlocking {
        // Season change: the calendar already says 2031 while the last finished race is from 2030.
        val results = """
            {"MRData":{"RaceTable":{"season":"2030","Races":[{"season":"2030","round":"24","raceName":"Finale GP","date":"2030-12-01",
              "Results":[{"number":"1","position":"1","Driver":{"driverId":"a","code":"AAA","givenName":"A","familyName":"Aa"},
                "Constructor":{"constructorId":"x","name":"X"},"laps":"58","status":"Finished","Time":{"time":"1:30:00.000"}}]}]}}}
        """.trimIndent()
        val repo = repo(RecordingPastRaces()) { url ->
            if (url.contains("/last/results")) HttpStatusCode.OK to results else HttpStatusCode.OK to calendar("2031")
        }

        val last = repo.getLastRaceSummary(forceRefresh = true)

        assertNotNull(last)
        assertEquals("Finale GP", last!!.first)
    }

    @Test
    fun lastRace_whenJolpicaFails_looksAtTheCurrentThenThePreviousSeasonInFirestore() = runBlocking {
        val finale = PastRace(
            season = "2030", round = 24, raceName = "Finale GP", circuitId = "c", circuitName = "C",
            country = "X", locality = "L", date = "2030-12-01"
        )
        // Only the structure of PastRace matters for which seasons are queried.
        val source = RecordingPastRaces(mapOf("2030" to listOf(finale)))
        repo(source) { url -> if (url.contains("current.json")) HttpStatusCode.OK to calendar("2031") else HttpStatusCode.NotFound to "no" }
            .getLastRaceSummary(forceRefresh = true)
        assertEquals(listOf("2031", "2030"), source.requestedSeasons)
    }
}
