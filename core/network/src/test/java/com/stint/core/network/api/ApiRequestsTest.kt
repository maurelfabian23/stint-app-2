package com.stint.core.network.api

import com.stint.core.network.client.RetryPolicy
import com.stint.core.network.client.StintHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The exact HTTP requests the API classes send (paths and query parameters). */
class ApiRequestsTest {

    private val urls = mutableListOf<String>()

    private fun client(body: String = "[]") = HttpClient(
        MockEngine { request ->
            urls += request.url.toString()
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
    ) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }

    private val noLimit = RateLimiter(minIntervalMillis = 0)

    @Test
    fun carData_unbounded_sendsOnlySessionAndDriver() = runBlocking {
        OpenF1Api(client(), noLimit).carData(sessionKey = 99, driverNumber = 4)
        assertEquals("https://api.openf1.org/v1/car_data?session_key=99&driver_number=4", urls.single())
    }

    @Test
    fun carData_window_sendsBothDateBounds_percentEncoded_whichOpenF1Accepts() = runBlocking {
        OpenF1Api(client(), noLimit).carData(99, 4, since = "2025-04-12T16:59:50Z", until = "2025-04-12T17:00:00Z")
        val url = urls.single()
        assertTrue(url, url.contains("date%3E=2025-04-12T16%3A59%3A50Z"))
        assertTrue(url, url.contains("date%3C=2025-04-12T17%3A00%3A00Z"))
    }

    @Test
    fun sessions_countryWithSpaces_isEncodedByKtor_notByHand() = runBlocking {
        OpenF1Api(client(), noLimit).sessions(countryName = "United States", year = 2026)
        val url = urls.single()
        assertTrue(url, url.contains("country_name=United%20States") || url.contains("country_name=United+States"))
        assertTrue(url, url.contains("year=2026"))
    }

    @Test
    fun sessions_withoutFilters_sendsNoQuery() = runBlocking {
        OpenF1Api(client(), noLimit).sessions(countryName = null, year = null)
        assertFalse(urls.single().contains("?"))
    }

    @Test
    fun jolpica_usesTheLimitParameter() = runBlocking {
        val api = JolpicaApi(client("""{"MRData":{"StandingsTable":{"StandingsLists":[]}}}"""), noLimit)
        api.driverStandings(limit = 100)
        assertEquals("https://api.jolpi.ca/ergast/f1/current/driverStandings.json?limit=100", urls.single())
    }

    @Test
    fun everyEndpoint_goesThroughTheRateLimiter() = runBlocking {
        // 13 endpoints, 20 ms apart: if any of them bypassed the limiter the batch would finish sooner.
        val api = OpenF1Api(client(), RateLimiter(minIntervalMillis = 20))
        val started = System.currentTimeMillis()
        api.latestSessions(); api.session(1); api.sessions(null, null); api.latestDrivers()
        api.drivers(1); api.intervals(1); api.laps(1); api.stints(1); api.weather(1); api.raceControl(1)
        api.positions(1); api.carData(1, 1); api.teamRadio(1, 1)
        val elapsed = System.currentTimeMillis() - started

        assertEquals(13, urls.size)
        assertTrue("12 gaps of 20 ms expected, took $elapsed ms", elapsed >= 220)
    }
}
