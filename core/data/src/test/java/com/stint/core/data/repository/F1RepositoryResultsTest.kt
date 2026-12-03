package com.stint.core.data.repository

import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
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
import java.time.Instant

/** List of finished weekends and race classification (the "Resultados" tab). */
class F1RepositoryResultsTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val text = headersOf(HttpHeaders.ContentType, "text/plain")

    private class Backup(private val races: List<PastRace> = emptyList()) : PastRacesDataSource {
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean) = races
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean) =
            races.firstOrNull { it.round == round }
    }

    private fun repo(backup: PastRacesDataSource = Backup(), handler: (String) -> Pair<HttpStatusCode, String>): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val (status, body) = handler(request.url.toString())
            respond(body, status, if (status == HttpStatusCode.OK) json else text)
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        return F1RepositoryImpl(
            JolpicaApi(client), OpenF1Api(client),
            databaseProvider = { null },
            pastRacesDataSource = backup,
            now = { Instant.parse("2026-04-01T00:00:00Z") }
        )
    }

    private val calendar = """
        {"MRData":{"RaceTable":{"season":"2026","Races":[
          {"season":"2026","round":"1","raceName":"First GP","date":"2026-03-08","time":"05:00:00Z"},
          {"season":"2026","round":"2","raceName":"Second GP","date":"2026-03-15","time":"07:00:00Z"},
          {"season":"2026","round":"3","raceName":"Future GP","date":"2026-05-03","time":"20:00:00Z"}
        ]}}}
    """.trimIndent()

    private fun resultsBody(round: Int, results: String) = """
        {"MRData":{"RaceTable":{"season":"2026","Races":[
          {"season":"2026","round":"$round","raceName":"GP $round","date":"2026-03-08","Results":[$results]}
        ]}}}
    """.trimIndent()

    private val winnerRow = """
        {"number":"1","position":"1","points":"25","grid":"3","laps":"57","status":"Finished",
         "Driver":{"driverId":"norris","permanentNumber":"4","code":"NOR","givenName":"Lando","familyName":"Norris"},
         "Constructor":{"constructorId":"mclaren","name":"McLaren"},
         "Time":{"time":"1:30:00.000"},"FastestLap":{"rank":"1","Time":{"time":"1:20.000"}}}
    """.trimIndent()

    private val retiredRow = """
        {"number":"16","position":"2","positionText":"R","grid":"1","laps":"10","status":"Engine",
         "Driver":{"driverId":"leclerc","givenName":"Charles","familyName":"Leclerc"}}
    """.trimIndent()

    private fun backupRace(round: Int) = PastRace(
        season = "2026", round = round, raceName = "Backup GP", circuitId = "", circuitName = "",
        country = "", locality = "", date = "2026-03-08",
        results = listOf(
            PastRaceResult(
                position = 1, positionText = "1", points = 25f, driverId = "piastri", permanentNumber = "81",
                driverCode = "PIA", givenName = "Oscar", familyName = "Piastri", fullName = "Oscar Piastri",
                constructorId = "mclaren", constructorName = "McLaren", grid = 1, laps = 57, status = "Finished"
            )
        )
    )

    private fun api(winners: () -> Pair<HttpStatusCode, String>): (String) -> Pair<HttpStatusCode, String> = { url ->
        when {
            url.contains("/current.json") -> HttpStatusCode.OK to calendar
            url.contains("/results/1.json") -> winners()
            else -> HttpStatusCode.NotFound to "no"
        }
    }

    private val down: () -> Pair<HttpStatusCode, String> = { HttpStatusCode.TooManyRequests to "slow down" }

    @Test
    fun completedWeekends_areOnlyStartedRaces_newestFirst_withoutInventedWinners() = runBlocking {
        val weekends = repo(handler = api { HttpStatusCode.OK to resultsBody(1, winnerRow) }).getCompletedWeekends()

        assertEquals(listOf(2, 1), weekends.map { it.round })
        assertNull("round 2 has no published results", weekends[0].winner)
        assertEquals("NOR", weekends[1].winner?.driverCode)
    }

    @Test
    fun completedWeekends_whenJolpicaFails_useTheBackup() = runBlocking {
        val weekends = repo(Backup(listOf(backupRace(1))), api(down)).getCompletedWeekends()

        assertEquals("PIA", weekends.single { it.round == 1 }.winner?.driverCode)
    }

    @Test
    fun completedWeekends_whenNothingKnowsTheWinners_throwTheTypedError() = runBlocking {
        try {
            repo(handler = api(down)).getCompletedWeekends()
            fail("must surface the failure")
        } catch (e: ApiException.RateLimited) {
            // expected
        }
        Unit
    }

    @Test
    fun completedWeekends_whenAForcedRefreshFails_throwEvenWithABackup() = runBlocking {
        try {
            repo(Backup(listOf(backupRace(1))), api(down)).getCompletedWeekends(forceRefresh = true)
            fail("the screen keeps its data and reports the failure")
        } catch (e: ApiException.RateLimited) {
            // expected
        }
        Unit
    }

    @Test
    fun classification_mapsRealValues_andLeavesMissingOnesEmpty() = runBlocking {
        val race = repo { HttpStatusCode.OK to resultsBody(1, "$winnerRow,$retiredRow") }
            .getRaceClassification(round = 1, season = "2026")!!

        val (winner, retired) = race.results
        assertEquals("1", winner.permanentNumber)
        assertEquals(2, winner.positionsGained)
        assertEquals(1, winner.fastestLapRank)
        assertEquals("LEC", retired.driverCode)
        assertEquals("Engine", retired.status)
        assertNull(retired.time)
        assertEquals("", retired.constructorId)
    }

    @Test
    fun classification_withoutResults_isNull() = runBlocking {
        val repo = repo { HttpStatusCode.OK to """{"MRData":{"RaceTable":{"season":"2026","Races":[]}}}""" }

        assertNull(repo.getRaceClassification(round = 3, season = "2026"))
    }

    @Test
    fun classification_whenJolpicaFails_usesTheBackup_orThrows() = runBlocking {
        val fromBackup = repo(Backup(listOf(backupRace(1)))) { down() }.getRaceClassification(1, "2026")
        assertEquals("PIA", fromBackup?.winner?.driverCode)

        try {
            repo { down() }.getRaceClassification(1, "2026")
            fail("nothing to show: the failure must surface")
        } catch (e: ApiException.RateLimited) {
            // expected
        }
        Unit
    }
}
