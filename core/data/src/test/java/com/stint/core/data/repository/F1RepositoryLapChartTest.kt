package com.stint.core.data.repository

import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.core.model.RaceLapData
import com.stint.core.network.api.JolpicaApi
import com.stint.core.network.api.OpenF1Api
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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/** The race flow: paginated lap data joined with the classification. */
class F1RepositoryLapChartTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val text = headersOf(HttpHeaders.ContentType, "text/plain")
    private val requests = mutableListOf<String>()

    private val noBackup = object : PastRacesDataSource {
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean) = emptyList<PastRace>()
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean) = null
    }

    private fun repo(handler: (path: String, offset: Int) -> Pair<HttpStatusCode, String>): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val offset = request.url.parameters["offset"]?.toInt() ?: 0
            requests += "$path@$offset"
            val (status, body) = handler(path, offset)
            respond(body, status, if (status == HttpStatusCode.OK) json else text)
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        return F1RepositoryImpl(JolpicaApi(client), OpenF1Api(client), databaseProvider = { null }, pastRacesDataSource = noBackup)
    }

    private fun resultRow(id: String, position: Int, grid: Int, laps: Int, status: String, positionText: String = "$position") =
        """{"number":"$position","position":"$position","positionText":"$positionText","grid":"$grid","laps":"$laps",
            "status":"$status","Driver":{"driverId":"$id","code":"${id.uppercase()}","givenName":"$id","familyName":"$id"},
            "Constructor":{"constructorId":"mclaren","name":"McLaren"}}"""

    private val classification = """{"MRData":{"RaceTable":{"Races":[{"season":"2026","round":"1","raceName":"GP","date":"2026-03-08",
        "Results":[${resultRow("aaa", 1, 2, 2, "Finished")},${resultRow("bbb", 2, 0, 2, "Finished")},
        ${resultRow("ccc", 3, 1, 1, "Retired", "R")},${resultRow("ddd", 4, 3, 0, "Did not start", "W")}]}]}}}"""

    private fun timing(id: String, position: Int) = """{"driverId":"$id","position":"$position"}"""

    /** Two pages: the second lap only arrives with offset 100. */
    private fun laps(offset: Int): String {
        val lap = if (offset == 0) {
            """{"number":"1","Timings":[${timing("aaa", 1)},${timing("ccc", 2)},${timing("bbb", 3)}]}"""
        } else {
            """{"number":"2","Timings":[${timing("aaa", 1)},${timing("bbb", 2)}]}"""
        }
        return """{"MRData":{"total":"105","RaceTable":{"Races":[{"Laps":[$lap]}]}}}"""
    }

    private val pitStops =
        """{"MRData":{"total":"1","RaceTable":{"Races":[{"PitStops":[{"driverId":"bbb","lap":"1"}]}]}}}"""

    private val api: (String, Int) -> Pair<HttpStatusCode, String> = { path, offset ->
        HttpStatusCode.OK to when {
            path.endsWith("/results.json") -> classification
            path.endsWith("/laps.json") -> laps(offset)
            else -> pitStops
        }
    }

    @Test
    fun lapChart_joinsEveryPageWithTheClassification() = runBlocking {
        val chart = repo(api).getLapChart(round = 1, season = "2026")!!

        assertEquals(2, chart.totalLaps)
        assertEquals("who did not start has no line", listOf("aaa", "bbb", "ccc"), chart.drivers.map { it.driverId })
        val (winner, pitLaneStarter, retired) = chart.drivers
        assertEquals(listOf(1, 1), winner.positions)
        assertEquals(1, winner.positionsGained)
        assertNull(pitLaneStarter.grid)
        assertEquals("behind the last grid slot", 3, pitLaneStarter.startPosition)
        assertEquals(listOf(1), pitLaneStarter.pitLaps)
        assertEquals(listOf(2), retired.positions)
        assertEquals(false, retired.finished)
    }

    @Test
    fun completeLapData_isDownloadedOnlyOnce() = runBlocking {
        val repo = repo(api)

        repo.getLapChart(round = 1, season = "2026")
        repo.getLapChart(round = 1, season = "2026")

        assertEquals(2, requests.count { "/laps.json" in it })
    }

    @Test
    fun incompleteLapData_isShownButAskedForAgain() = runBlocking {
        val repo = repo { path, offset ->
            if (path.endsWith("/laps.json")) {
                // Only the first lap has been published so far.
                HttpStatusCode.OK to laps(0).replace("\"105\"", "\"3\"")
            } else {
                api(path, offset)
            }
        }

        assertEquals(1, repo.getLapChart(round = 1, season = "2026")!!.totalLaps)
        repo.getLapChart(round = 1, season = "2026")

        assertEquals(2, requests.count { "/laps.json" in it })
    }

    @Test
    fun noPublishedLaps_isNull() = runBlocking {
        val repo = repo { path, offset ->
            if (path.endsWith("/laps.json")) {
                HttpStatusCode.OK to """{"MRData":{"total":"0","RaceTable":{"Races":[]}}}"""
            } else {
                api(path, offset)
            }
        }

        assertNull(repo.getLapChart(round = 1, season = "2026"))
    }

    @Test
    fun rateLimitedLaps_surfaceTheError() = runBlocking {
        val repo = repo { path, offset ->
            if (path.endsWith("/laps.json")) HttpStatusCode.TooManyRequests to "slow down" else api(path, offset)
        }

        try {
            repo.getLapChart(round = 1, season = "2026")
            fail("nothing cached: the failure must surface")
        } catch (e: ApiException.RateLimited) {
            // expected
        }
        Unit
    }

    @Test
    fun completeness_needsEveryLapOfTheWinner() {
        val winner = PastRaceResult(
            position = 1, positionText = "1", points = 25f, driverId = "aaa", permanentNumber = "1",
            driverCode = "AAA", givenName = "a", familyName = "a", fullName = "a a", constructorId = "c",
            constructorName = "C", grid = 1, laps = 2, status = "Finished"
        )
        val race = PastRace("2026", 1, "GP", "", "", "", "", "2026-03-08", results = listOf(winner))

        assertEquals(true, RaceLapData(mapOf("aaa" to listOf(1, 1)), emptyMap()).isCompleteFor(race))
        assertEquals(false, RaceLapData(mapOf("aaa" to listOf(1)), emptyMap()).isCompleteFor(race))
    }
}
