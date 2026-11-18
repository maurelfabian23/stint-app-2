package com.stint.core.data.repository

import com.stint.core.model.GrandPrix
import com.stint.core.model.PastRace
import com.stint.core.model.Session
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Contract: when an API is rate limited, down or empty the repository NEVER fabricates results,
 * telemetry or radios. It returns "nothing" (empty/null) or throws, and the UI says so.
 */
class F1RepositoryHonestDataTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val text = headersOf(HttpHeaders.ContentType, "text/plain")

    private val noPastRaces = object : PastRacesDataSource {
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean): List<PastRace> = emptyList()
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean): PastRace? = null
    }

    /** Every request goes through [handler]: (url) -> (status, body). */
    private fun repo(handler: (String) -> Pair<HttpStatusCode, String>): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val (status, body) = handler(request.url.toString())
            respond(body, status, if (status == HttpStatusCode.OK) json else text)
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        return F1RepositoryImpl(JolpicaApi(client), OpenF1Api(client), databaseProvider = { null }, pastRacesDataSource = noPastRaces)
    }

    private val rateLimited: (String) -> Pair<HttpStatusCode, String> =
        { HttpStatusCode.TooManyRequests to "Too Many Requests" }

    private fun grandPrix() = GrandPrix(
        season = "2026", round = "5", raceName = "Test GP", circuitId = "monza", circuitName = "Monza",
        locality = "Monza", country = "Italy", raceDate = "2026-09-06", raceTime = "13:00:00Z",
        raceInstant = null, sessions = emptyList()
    )

    private fun session(id: String, name: String) = Session(id, name, id.uppercase(), null)

    // ---- results -----------------------------------------------------------------------------

    @Test
    fun raceResults_whenEveryApiIsRateLimited_areEmpty_notGenerated() = runBlocking {
        val results = repo(rateLimited).getSessionResults(grandPrix(), session("race", "Carrera"), openF1SessionKey = null, forceRefresh = true)
        assertTrue("no real data => no rows", results.isEmpty())
    }

    @Test
    fun qualifyingResults_whenApiHasNoData_areEmpty_notGenerated() = runBlocking {
        val results = repo(rateLimited).getSessionResults(grandPrix(), session("qualifying", "Clasificación"), openF1SessionKey = null, forceRefresh = true)
        assertTrue(results.isEmpty())
    }

    @Test
    fun practiceResults_whenOpenF1Fails_throws_insteadOfInventingTimes() = runBlocking {
        val repo = repo(rateLimited)
        try {
            repo.getSessionResults(grandPrix(), session("fp1", "Práctica Libre 1"), openF1SessionKey = 9999L, forceRefresh = true)
            fail("A failed fetch with nothing cached must surface as an error")
        } catch (e: Exception) {
            // expected: the UI shows "could not load" with retry
        }
        Unit
    }

    @Test
    fun practiceResults_withoutSessionKey_areEmpty() = runBlocking {
        val results = repo(rateLimited).getSessionResults(grandPrix(), session("fp1", "Práctica Libre 1"), openF1SessionKey = null, forceRefresh = true)
        assertTrue(results.isEmpty())
    }

    @Test
    fun raceResults_fromJolpica_keepOnlyRealValues() = runBlocking {
        val body = """
            {"MRData":{"RaceTable":{"season":"2026","round":"5","Races":[{"season":"2026","round":"5","raceName":"Test GP","date":"2026-09-06",
              "Results":[
                {"number":"1","position":"1","Driver":{"driverId":"a","code":"AAA","givenName":"A","familyName":"Aa"},
                 "Constructor":{"constructorId":"mclaren","name":"McLaren"},"laps":"53","status":"Finished",
                 "Time":{"millis":"5000000","time":"1:23:20.000"},"FastestLap":{"rank":"1","lap":"40","Time":{"time":"1:21.000"}}},
                {"number":"2","position":"2","Driver":{"driverId":"b","code":"BBB","givenName":"B","familyName":"Bb"},
                 "Constructor":{"constructorId":"ferrari","name":"Ferrari"},"laps":"53","status":"Finished","Time":{"millis":"5001000","time":"+1.000"}},
                {"number":"3","position":"3","Driver":{"driverId":"c","code":"CCC","givenName":"C","familyName":"Cc"},
                 "Constructor":{"constructorId":"williams","name":"Williams"},"laps":"20","status":"Engine"}
              ]}]}}}
        """.trimIndent()
        val rows = repo { url -> if (url.contains("/results.json")) HttpStatusCode.OK to body else HttpStatusCode.NotFound to "no" }
            .getSessionResults(grandPrix(), session("race", "Carrera"), openF1SessionKey = null, forceRefresh = true)

        assertEquals(listOf("AAA", "BBB", "CCC"), rows.map { it.code })
        assertEquals("1:23:20.000", rows[0].timeOrGap)
        assertEquals("+1.000", rows[1].timeOrGap)
        assertEquals("Engine", rows[2].timeOrGap)            // real retirement reason, not "+0.000s"
        assertEquals(53, rows[0].laps)
        assertEquals("1:21.000", rows[0].bestLapTime)
        assertTrue("tyre compound is unknown, not guessed", rows.all { it.tyreCompound == null })
    }

    @Test
    fun resultsFromSessionKey_nonPositiveKey_isEmpty() = runBlocking {
        assertTrue(repo(rateLimited).getSessionResults(0L).isEmpty())
    }

    // ---- live data / telemetry / radios ------------------------------------------------------

    @Test
    fun liveSessionData_whenOpenF1Fails_throws_noFabricatedSingaporeSession() = runBlocking {
        try {
            repo(rateLimited).getLiveSessionData(1234L)
            fail("Live data must fail loudly, not return a made-up session")
        } catch (e: Exception) {
            // expected
        }
        Unit
    }

    @Test
    fun latestSession_whenOpenF1Fails_throws_noFallbackSession() = runBlocking {
        try {
            repo(rateLimited).getLatestSession()
            fail("Expected an error")
        } catch (e: Exception) {
            // expected
        }
        Unit
    }

    @Test
    fun telemetry_whenThereIsNoSample_isNull_notSeedValues() = runBlocking {
        val telemetry = repo { HttpStatusCode.OK to "[]" }.getDriverTelemetry(1234L, 1)
        assertNull(telemetry)
    }

    @Test
    fun telemetry_usesTheLatestRealSample() = runBlocking {
        val body = """[{"driver_number":1,"speed":100,"rpm":9000,"n_gear":4,"throttle":50,"brake":0,"drs":0},
                       {"driver_number":1,"speed":312,"rpm":11800,"n_gear":8,"throttle":100,"brake":0,"drs":12}]"""
        val telemetry = repo { HttpStatusCode.OK to body }.getDriverTelemetry(1234L, 1)
        assertNotNull(telemetry)
        assertEquals(312, telemetry!!.speed)
        assertTrue(telemetry.drs)
    }

    @Test
    fun radios_whenApiFails_areEmpty_notInventedClips() = runBlocking {
        assertTrue(repo(rateLimited).getDriverRadios(1234L, 44).isEmpty())
    }

    @Test
    fun radios_skipEntriesWithoutRecording() = runBlocking {
        val body = """[{"driver_number":44,"date":"2026-01-01T10:00:00","recording_url":"https://example.com/a.mp3"},
                       {"driver_number":44,"date":"2026-01-01T10:05:00"}]"""
        val clips = repo { HttpStatusCode.OK to body }.getDriverRadios(1234L, 44)
        assertEquals(1, clips.size)
        assertEquals("https://example.com/a.mp3", clips.single().audioUrl)
    }
}
