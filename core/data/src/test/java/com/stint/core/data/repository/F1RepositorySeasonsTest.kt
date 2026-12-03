package com.stint.core.data.repository

import androidx.test.core.app.ApplicationProvider
import com.stint.core.database.StintDatabase
import com.stint.core.model.PastRace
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** Season lists: earlier seasons, and what the tab can show without network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class F1RepositorySeasonsTest {

    private val db = StintDatabase.createInMemory(ApplicationProvider.getApplicationContext())
    private val requests = mutableListOf<String>()
    private var offline = false

    private val noBackup = object : PastRacesDataSource {
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean) = emptyList<PastRace>()
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean) = null
    }

    @After
    fun tearDown() = db.close()

    private fun calendar(season: String) = """
        {"MRData":{"RaceTable":{"season":"$season","Races":[
          {"season":"$season","round":"1","raceName":"First GP","date":"$season-03-05","time":"15:00:00Z",
           "SprintShootout":{"date":"$season-03-04","time":"10:00:00Z"}}
        ]}}}
    """.trimIndent()

    private fun winners(season: String) = """
        {"MRData":{"RaceTable":{"season":"$season","Races":[{"season":"$season","round":"1","raceName":"First GP",
          "date":"$season-03-05","Results":[{"number":"1","position":"1",
          "Driver":{"driverId":"max_verstappen","code":"VER","givenName":"Max","familyName":"Verstappen"},
          "Constructor":{"constructorId":"red_bull","name":"Red Bull"}}]}]}}}
    """.trimIndent()

    /** A fresh repository over the same database: what a restart of the app sees. */
    private fun repo(): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            requests += path
            val season = if ("2023" in path) "2023" else "2026"
            val status = if (offline) HttpStatusCode.ServiceUnavailable else HttpStatusCode.OK
            val body = if (path.endsWith("/results/1.json")) winners(season) else calendar(season)
            respond(
                body, status,
                headersOf(HttpHeaders.ContentType, if (offline) "text/plain" else "application/json")
            )
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        return F1RepositoryImpl(
            JolpicaApi(client), OpenF1Api(client),
            databaseProvider = { db },
            pastRacesDataSource = noBackup,
            now = { Instant.parse("2026-04-01T00:00:00Z") }
        )
    }

    @Test
    fun earlierSeason_isStored_andServedWithoutAskingAgain() = runBlocking {
        val first = repo().getCompletedWeekends(season = "2023")

        assertEquals("VER", first.single().winner?.driverCode)
        assertEquals(listOf("sq", "race"), first.single().grandPrix.sessions.map { it.id })

        requests.clear()
        offline = true
        assertEquals(first, repo().getCompletedWeekends(season = "2023"))
        assertEquals("only the current calendar is looked at", 0, requests.count { "2023" in it })
    }

    @Test
    fun currentSeasonList_survivesARestartWithoutNetwork() = runBlocking {
        val online = repo().getCompletedWeekends()

        offline = true
        assertEquals(online, repo().getCompletedWeekends())
    }

    @Test
    fun forcedRefreshWithoutNetwork_stillReportsTheFailure() = runBlocking {
        repo().getCompletedWeekends()
        offline = true

        try {
            repo().getCompletedWeekends(forceRefresh = true)
            fail("the screen keeps its list and shows the error")
        } catch (e: ApiException.ServerError) {
            // expected
        }
        Unit
    }

    @Test
    fun neverSeenSeason_withoutNetwork_isAnError_notAnEmptyList() = runBlocking {
        repo().getSeasonCalendar()
        offline = true

        try {
            repo().getCompletedWeekends(season = "2023")
            fail("nothing stored for 2023")
        } catch (e: ApiException.ServerError) {
            // expected
        }
        assertNull(db.raceDocumentsDao.getSeason("2023", final = true))
    }
}
