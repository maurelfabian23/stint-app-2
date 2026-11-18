package com.stint.core.data.repository

import com.stint.core.model.GrandPrix
import com.stint.core.model.PastRace
import com.stint.core.model.Session
import com.stint.core.network.api.JolpicaApi
import com.stint.core.network.api.OpenF1Api
import com.stint.core.network.api.RateLimiter
import com.stint.core.network.client.ApiException
import com.stint.core.network.client.RetryPolicy
import com.stint.core.network.client.StintHttpClient
import com.stint.core.network.datasource.PastRacesDataSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/** Request economy and failure typing of the repository, observed through the real HTTP stack. */

class RepositoryRobustnessTest {

    private val requested = CopyOnWriteArrayList<String>()

    private val noPastRaces = object : PastRacesDataSource {
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean): List<PastRace> = emptyList()
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean): PastRace? = null
    }

    private fun repo(handler: (String) -> Pair<HttpStatusCode, String>): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val url = request.url.toString()
            requested += url
            val (status, body) = handler(url)
            respond(body, status, headersOf(HttpHeaders.ContentType, if (status == HttpStatusCode.OK) "application/json" else "text/plain"))
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        val noLimit = RateLimiter(minIntervalMillis = 0)
        return F1RepositoryImpl(JolpicaApi(client, noLimit), OpenF1Api(client, noLimit), { null }, noPastRaces)
    }

    private fun ok(body: String) = HttpStatusCode.OK to body

    // ---- telemetry: download the tail of the session, not all of it ---------------------------

    private val sample = """[{"driver_number":1,"speed":100,"rpm":9000,"n_gear":4,"throttle":50,"brake":0,"drs":0},
                             {"driver_number":1,"speed":312,"rpm":11800,"n_gear":8,"throttle":100,"brake":0,"drs":12}]"""

    private fun session(end: String) =
        """[{"session_key":77,"session_name":"Qualifying","date_start":"2025-04-12T16:00:00+00:00","date_end":"$end"}]"""

    @Test
    fun telemetry_ofAFinishedSession_isRequestedForItsLastSecondsOnly() = runBlocking {
        val repo = repo { url -> if (url.contains("/sessions")) ok(session("2025-04-12T17:00:00+00:00")) else ok(sample) }

        val telemetry = repo.getDriverTelemetry(77L, 1)

        assertEquals(312, telemetry!!.speed)
        val carData = requested.single { it.contains("/car_data") }
        assertTrue(carData, carData.contains("date%3E=2025-04-12T16%3A59%3A50Z"))
        assertTrue(carData, carData.contains("date%3C=2025-04-12T17%3A00%3A00Z"))
    }

    @Test
    fun telemetry_ofALiveSession_hasNoUpperBound() = runBlocking {
        val future = java.time.Instant.now().plusSeconds(3600).toString()
        val repo = repo { url -> if (url.contains("/sessions")) ok(session(future)) else ok(sample) }

        repo.getDriverTelemetry(77L, 1)

        val carData = requested.single { it.contains("/car_data") }
        assertTrue(carData, carData.contains("date%3E="))
        assertFalse("a live session has no end yet: only a lower bound", carData.contains("date%3C="))
    }

    @Test
    fun telemetry_whenTheSessionLookupFails_stillWorksUnbounded() = runBlocking {
        val repo = repo { url -> if (url.contains("/sessions")) HttpStatusCode.TooManyRequests to "slow down" else ok(sample) }

        val telemetry = repo.getDriverTelemetry(77L, 1)

        assertNotNull(telemetry)
        assertFalse(requested.single { it.contains("/car_data") }.contains("date%3E"))
    }

    // ---- one request where there used to be two -------------------------------------------------

    private val driverStandings = """
        {"MRData":{"StandingsTable":{"season":"2026","StandingsLists":[{"season":"2026","round":"5","DriverStandings":[
          {"position":"1","positionText":"1","points":"100","wins":"3",
           "Driver":{"driverId":"max","permanentNumber":"1","code":"VER","givenName":"Max","familyName":"Verstappen","nationality":"Dutch"},
           "Constructors":[{"constructorId":"red_bull","name":"Red Bull","nationality":"Austrian"}]}]}]}}}
    """.trimIndent()

    private val constructorStandings = """
        {"MRData":{"StandingsTable":{"season":"2026","StandingsLists":[{"season":"2026","round":"5","ConstructorStandings":[
          {"position":"1","positionText":"1","points":"150","wins":"4",
           "Constructor":{"constructorId":"red_bull","name":"Red Bull","nationality":"Austrian"}}]}]}}}
    """.trimIndent()

    @Test
    fun driverAndConstructorStandings_loadedTogether_shareOnePolesRequest() = runBlocking {
        val repo = repo { url ->
            when {
                url.contains("driverStandings") -> ok(driverStandings)
                url.contains("constructorStandings") -> ok(constructorStandings)
                else -> ok("""{"MRData":{"RaceTable":{"Races":[]}}}""")
            }
        }

        val (drivers, constructors) = listOf(
            async { repo.getDriverStandings(forceRefresh = true) },
            async { repo.getConstructorStandings(forceRefresh = true) }
        ).awaitAll().let { it[0] to it[1] }

        assertEquals(1, drivers.size)
        assertEquals(1, constructors.size)
        assertEquals("Jolpica allows 500 requests/hour: the pole table must be fetched once", 1,
            requested.count { it.contains("qualifying/1.json") })
        assertEquals("headshots too", 1, requested.count { it.contains("/drivers") && it.contains("latest") })
    }

    // ---- failures keep their meaning ------------------------------------------------------------

    @Test
    fun rateLimitedOpenF1_surfacesAsRateLimited_notAGenericFailure() = runBlocking {
        val repo = repo { HttpStatusCode.TooManyRequests to "Too Many Requests" }
        val gp = GrandPrix(
            season = "2026", round = "5", raceName = "GP", circuitId = "c", circuitName = "C", locality = "L",
            country = "X", raceDate = "2026-05-03", raceTime = "13:00:00Z", raceInstant = null
        )

        try {
            repo.getSessionResults(gp, Session("fp1", "Práctica Libre 1", "FP1", null), openF1SessionKey = 9L, forceRefresh = true)
            fail("expected the rate limit to propagate")
        } catch (e: ApiException.RateLimited) {
            assertEquals(429, e.statusCode)
        }
    }

    @Test
    fun accessDenied_forRealtimeData_isTyped() = runBlocking {
        // OpenF1 serves real-time data only to paying subscribers; the UI can say exactly that.
        val repo = repo { HttpStatusCode.Forbidden to "forbidden" }
        try {
            repo.getLiveSessionData(9L)
            fail("expected AccessDenied")
        } catch (e: ApiException.AccessDenied) {
            assertEquals(403, e.statusCode)
        }
    }
}
