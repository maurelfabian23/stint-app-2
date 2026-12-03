package com.stint.core.data.repository

import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.network.api.JolpicaApi
import com.stint.core.network.api.OpenF1Api
import com.stint.core.network.client.RetryPolicy
import com.stint.core.network.client.StintHttpClient
import com.stint.core.network.datasource.PastRacesDataSource
import com.stint.core.network.dto.OpenF1SessionDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Every session of a weekend: OpenF1 session keys and the practice classification. */
class F1RepositorySessionsTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val text = headersOf(HttpHeaders.ContentType, "text/plain")
    private val requests = mutableListOf<String>()

    private val noBackup = object : PastRacesDataSource {
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean) =
            emptyList<com.stint.core.model.PastRace>()
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean) = null
    }

    private fun repo(handler: (String) -> Pair<HttpStatusCode, String>): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            requests += path
            val (status, body) = handler(path)
            respond(body, status, if (status == HttpStatusCode.OK) json else text)
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        return F1RepositoryImpl(JolpicaApi(client), OpenF1Api(client), databaseProvider = { null }, pastRacesDataSource = noBackup)
    }

    private val notFound = HttpStatusCode.NotFound to """{"detail":"No results found."}"""

    private val drivers = """
        [{"driver_number":12,"name_acronym":"ANT","first_name":"Kimi","last_name":"Antonelli","team_name":"Mercedes"},
         {"driver_number":63,"name_acronym":"RUS","first_name":"George","last_name":"Russell","team_name":"Mercedes"},
         {"driver_number":3,"name_acronym":"VER","first_name":"Max","last_name":"Verstappen","team_name":"Red Bull Racing"}]
    """.trimIndent()

    private fun session(id: String, start: String) = Session(id, id, id, Instant.parse(start))

    private fun grandPrix(vararg sessions: Session) = GrandPrix(
        season = "2026", round = "4", raceName = "Miami Grand Prix", circuitId = "miami", circuitName = "Miami",
        locality = "Miami", country = "USA", raceDate = "2026-05-03", raceTime = null, raceInstant = null,
        sessions = sessions.toList()
    )

    private suspend fun F1RepositoryImpl.practice(): List<SessionResultRow> {
        val fp1 = session("fp1", "2026-05-01T16:00:00Z")
        return getSessionResults(grandPrix(fp1), fp1, openF1SessionKey = 11L, forceRefresh = true)
    }

    @Test
    fun practice_usesTheOfficialClassification_withoutDownloadingEveryLap() = runBlocking {
        val result = """
            [{"position":2,"driver_number":63,"number_of_laps":16,"duration":82.649,"gap_to_leader":0.249},
             {"position":1,"driver_number":12,"number_of_laps":14,"duration":82.4,"gap_to_leader":0},
             {"position":null,"driver_number":3,"number_of_laps":0,"duration":null,"gap_to_leader":null}]
        """.trimIndent()
        val rows = repo { path ->
            when {
                path.endsWith("/session_result") -> HttpStatusCode.OK to result
                path.endsWith("/drivers") -> HttpStatusCode.OK to drivers
                else -> notFound
            }
        }.practice()

        assertEquals(listOf("ANT", "RUS", "VER"), rows.map { it.code })
        assertEquals(listOf("1:22.400", "+0.249s", SessionResultRow.NO_TIME), rows.map { it.timeOrGap })
        assertEquals(listOf(14, 16, 0), rows.map { it.laps })
        assertEquals("red_bull", rows[2].constructorId)
        assertNull(rows[2].bestLapTime)
        assertTrue(requests.none { it.endsWith("/laps") })
    }

    @Test
    fun practice_withoutOfficialClassification_isRankedFromLaps() = runBlocking {
        val laps = """
            [{"driver_number":63,"lap_number":2,"lap_duration":83.0},
             {"driver_number":12,"lap_number":3,"lap_duration":82.0}]
        """.trimIndent()
        val rows = repo { path ->
            when {
                path.endsWith("/laps") -> HttpStatusCode.OK to laps
                path.endsWith("/drivers") -> HttpStatusCode.OK to drivers
                else -> notFound
            }
        }.practice()

        assertEquals(listOf("ANT", "RUS"), rows.take(2).map { it.code })
    }

    @Test
    fun practice_whenOpenF1HasNothing_isEmpty_notAnError() = runBlocking {
        assertTrue(repo { notFound }.practice().isEmpty())
    }

    private fun openF1Session(key: Long, name: String, start: String, cancelled: Boolean = false) =
        OpenF1SessionDto(session_key = key, session_name = name, date_start = start, is_cancelled = cancelled)

    @Test
    fun sessionKeys_matchByKindAndNearestDate() {
        val calendar = listOf(
            session("fp1", "2026-05-01T16:00:00Z"),
            session("sq", "2026-05-01T20:30:00Z"),
            session("sprint", "2026-05-02T16:00:00Z"),
            session("qualy", "2026-05-02T20:00:00Z"),
            // The race was brought forward three hours after the calendar was published.
            session("race", "2026-05-03T20:00:00Z")
        )
        val openF1 = listOf(
            openF1Session(1, "Practice 1", "2026-05-01T16:00:00+00:00"),
            openF1Session(2, "Sprint Qualifying", "2026-05-01T20:30:00+00:00"),
            openF1Session(3, "Sprint", "2026-05-02T16:00:00+00:00"),
            openF1Session(4, "Qualifying", "2026-05-02T20:00:00+00:00"),
            openF1Session(5, "Race", "2026-05-03T17:00:00+00:00"),
            openF1Session(6, "Race", "2026-05-24T20:00:00+00:00"),
            openF1Session(7, "Day 1", "2026-05-01T16:00:00+00:00")
        )

        assertEquals(
            mapOf("fp1" to 1L, "sq" to 2L, "sprint" to 3L, "qualy" to 4L, "race" to 5L),
            matchSessionKeys(calendar, openF1)
        )
    }

    @Test
    fun sessionKeys_ignoreCancelledSessionsAndOtherWeekends() {
        val openF1 = listOf(
            openF1Session(1, "Race", "2026-05-03T20:00:00+00:00", cancelled = true),
            openF1Session(2, "Race", "2026-05-10T20:00:00+00:00")
        )

        assertTrue(matchSessionKeys(listOf(session("race", "2026-05-03T20:00:00Z")), openF1).isEmpty())
    }

    @Test
    fun sessionKeys_askOpenF1OncePerYear() = runBlocking {
        val repo = repo {
            HttpStatusCode.OK to """[{"session_key":9,"session_name":"Race","date_start":"2026-05-03T20:00:00+00:00"}]"""
        }
        val grandPrix = grandPrix(session("race", "2026-05-03T20:00:00Z"))

        assertEquals(mapOf("race" to 9L), repo.getWeekendSessionKeys(grandPrix))
        assertEquals(mapOf("race" to 9L), repo.getWeekendSessionKeys(grandPrix))
        assertEquals(1, requests.size)
    }

    @Test
    fun sprint_keepsPointsFromJolpica() = runBlocking {
        val body = """
            {"MRData":{"RaceTable":{"season":"2026","round":"4","Races":[{"season":"2026","round":"4","SprintResults":[
              {"number":"12","position":"1","points":"8","laps":"19","status":"Finished",
               "Driver":{"driverId":"antonelli","code":"ANT","givenName":"Kimi","familyName":"Antonelli"},
               "Constructor":{"constructorId":"mercedes","name":"Mercedes"},"Time":{"time":"30:00.000"}}
            ]}]}}}
        """.trimIndent()
        val sprint = session("sprint", "2026-05-02T16:00:00Z")

        val rows = repo { HttpStatusCode.OK to body }
            .getSessionResults(grandPrix(sprint), sprint, openF1SessionKey = null, forceRefresh = true)

        assertEquals(8f, rows.single().points!!, 0.001f)
    }
}
