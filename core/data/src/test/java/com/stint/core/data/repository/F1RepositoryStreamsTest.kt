package com.stint.core.data.repository

import com.stint.core.common.result.Result
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.PastRace
import com.stint.core.model.Session
import com.stint.core.network.api.JolpicaApi
import com.stint.core.network.api.OpenF1Api
import com.stint.core.network.api.RateLimiter
import com.stint.core.network.client.RetryPolicy
import com.stint.core.network.client.StintHttpClient
import com.stint.core.network.datasource.PastRacesDataSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * The cold flows the screens collect (`Loading` -> `Success`/`Error`), the Home dashboard assembled
 * from four sources, and the qualifying classification rebuilt from OpenF1. Everything goes through
 * the real HTTP stack with a [MockEngine]; there is no database (`databaseProvider = { null }`).
 */
class F1RepositoryStreamsTest {

    private val noPastRaces = object : PastRacesDataSource {
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean): List<PastRace> = emptyList()
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean): PastRace? = null
    }

    /** [handler] receives the full URL and answers `status to body`. */
    private fun repo(handler: (String) -> Pair<HttpStatusCode, String>): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val (status, body) = handler(request.url.toString())
            respond(
                body,
                status,
                headersOf(HttpHeaders.ContentType, if (status == HttpStatusCode.OK) "application/json" else "text/plain")
            )
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        val noLimit = RateLimiter(minIntervalMillis = 0)
        return F1RepositoryImpl(JolpicaApi(client, noLimit), OpenF1Api(client, noLimit), { null }, noPastRaces)
    }

    private fun ok(body: String) = HttpStatusCode.OK to body
    private val failing = HttpStatusCode.InternalServerError to "boom"
    private val emptyRaceTable = """{"MRData":{"RaceTable":{"Races":[]}}}"""

    // ---- fixtures ---------------------------------------------------------------------------------

    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss'Z'").withZone(ZoneOffset.UTC)

    private fun sessionJson(key: String, at: Instant) =
        """"$key":{"date":"${dateFmt.format(at)}","time":"${timeFmt.format(at)}"}"""

    private fun race(round: Int, name: String, raceAt: Instant, firstPracticeAt: Instant? = null) = """
        {"season":"2026","round":"$round","raceName":"$name","date":"${dateFmt.format(raceAt)}","time":"${timeFmt.format(raceAt)}",
         ${firstPracticeAt?.let { sessionJson("FirstPractice", it) + "," } ?: ""}
         "Circuit":{"circuitId":"c$round","circuitName":"Circuit $round","Location":{"locality":"L$round","country":"Country $round"}}}
    """.trimIndent()

    private fun calendar(vararg races: String) = """{"MRData":{"RaceTable":{"season":"2026","Races":[${races.joinToString(",")}]}}}"""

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

    private fun lastRace(vararg drivers: String) = """
        {"MRData":{"RaceTable":{"season":"2026","Races":[{"season":"2026","round":"4","raceName":"Last GP","date":"2026-04-20",
          "Results":[${drivers.mapIndexed { i, code -> raceResult(i + 1, code) }.joinToString(",")}]}]}}}
    """.trimIndent()

    private fun raceResult(position: Int, code: String) = """
        {"number":"$position","position":"$position","positionText":"$position","points":"${26 - position}",
         "Driver":{"driverId":"d$position","code":"$code","givenName":"G$position","familyName":"F$position"},
         "Constructor":{"constructorId":"c$position","name":"Team $position"},"laps":"58","status":"Finished","Time":{"time":"1:30:0$position.000"}}
    """.trimIndent()

    /** Routes the four Jolpica sources the dashboard needs. */
    private fun dashboardHandler(calendar: String, lastRace: String): (String) -> Pair<HttpStatusCode, String> = { url ->
        when {
            url.contains("/last/results") -> ok(lastRace)
            url.contains("constructorStandings") -> ok(constructorStandings)
            url.contains("driverStandings") -> ok(driverStandings)
            else -> ok(calendar)
        }
    }

    // ---- calendar stream ----------------------------------------------------------------------------

    @Test
    fun calendarStream_emitsLoadingThenTheSortedCalendar() = runBlocking {
        val soon = Instant.now().plus(Duration.ofDays(10))
        val repo = repo { ok(calendar(race(2, "Second GP", soon.plus(Duration.ofDays(14))), race(1, "First GP", soon))) }

        val emitted = repo.getSeasonCalendarStream().toList()

        assertEquals(Result.Loading, emitted[0])
        val calendar = (emitted[1] as Result.Success<List<GrandPrix>>).data
        assertEquals("sorted by round, whatever the order of the API", listOf("1", "2"), calendar.map { it.round })
        assertEquals("Circuit 1", calendar[0].circuitName)
        assertEquals("every weekend has at least its race session", "race", calendar[0].sessions.last().id)
        assertEquals(2, emitted.size)
    }

    @Test
    fun calendarStream_withoutCacheAndWithAFailingApi_endsInAnError() = runBlocking {
        val emitted = repo { failing }.getSeasonCalendarStream().toList()

        assertEquals(Result.Loading, emitted[0])
        assertTrue("no cache => the failure must reach the UI", emitted[1] is Result.Error)
    }

    // ---- standings streams --------------------------------------------------------------------------

    private fun standingsHandler(driversOk: Boolean = true, constructorsOk: Boolean = true): (String) -> Pair<HttpStatusCode, String> =
        { url ->
            when {
                url.contains("constructorStandings") -> if (constructorsOk) ok(constructorStandings) else failing
                url.contains("driverStandings") -> if (driversOk) ok(driverStandings) else failing
                else -> ok(emptyRaceTable)
            }
        }

    @Test
    fun driverStandingsStream_emitsLoadingThenTheStandings() = runBlocking {
        val emitted = repo(standingsHandler()).getDriverStandingsStream().toList()

        assertEquals(Result.Loading, emitted[0])
        val standings = (emitted[1] as Result.Success<List<com.stint.core.model.DriverStanding>>).data
        assertEquals(1, standings.size)
        assertEquals("VER", standings[0].code)
        assertEquals("red_bull", standings[0].constructorId)
    }

    @Test
    fun driverStandingsStream_withAFailingApiAndNoCache_endsInAnError() = runBlocking {
        val emitted = repo(standingsHandler(driversOk = false)).getDriverStandingsStream().toList()

        assertEquals(Result.Loading, emitted[0])
        assertTrue(emitted[1] is Result.Error)
    }

    @Test
    fun constructorStandingsStream_emitsLoadingThenTheStandings() = runBlocking {
        val emitted = repo(standingsHandler()).getConstructorStandingsStream().toList()

        assertEquals(Result.Loading, emitted[0])
        val standings = (emitted[1] as Result.Success<List<com.stint.core.model.ConstructorStanding>>).data
        assertEquals(listOf("Red Bull"), standings.map { it.name })
        assertEquals(4, standings[0].wins)
    }

    @Test
    fun constructorStandingsStream_withAFailingApiAndNoCache_endsInAnError() = runBlocking {
        val emitted = repo(standingsHandler(constructorsOk = false)).getConstructorStandingsStream().toList()

        assertEquals(Result.Loading, emitted[0])
        assertTrue(emitted[1] is Result.Error)
    }

    // ---- Home dashboard -----------------------------------------------------------------------------

    private suspend fun dashboard(repo: F1RepositoryImpl) =
        (repo.getHomeDashboardStream().toList().last() as Result.Success<HomeDashboardData>).data

    @Test
    fun dashboard_duringASession_isLive_andTargetsItsEnd() = runBlocking {
        val now = Instant.now()
        val fp1Start = now.minus(Duration.ofMinutes(30))
        val cal = calendar(race(1, "Live GP", now.plus(Duration.ofDays(2)), firstPracticeAt = fp1Start))

        val data = dashboard(repo(dashboardHandler(cal, lastRace("AAA", "BBB", "CCC", "DDD"))))

        assertEquals("Live GP", data.nextGp!!.raceName)
        assertTrue(data.isGpLive)
        assertEquals("fp1", data.activeOrNextSession!!.id)
        assertTrue(data.activeOrNextSession!!.isLive)
        // The countdown target while live is the end of the session (start + 2 h), formatted to the second.
        assertEquals(fp1Start.truncatedTo(java.time.temporal.ChronoUnit.SECONDS).plus(Duration.ofHours(2)), data.targetSessionTime)
    }

    @Test
    fun dashboard_beforeTheWeekend_targetsTheStartOfTheNextSession() = runBlocking {
        val now = Instant.now()
        val fp1Start = now.plus(Duration.ofHours(5))
        val cal = calendar(race(1, "Upcoming GP", now.plus(Duration.ofDays(3)), firstPracticeAt = fp1Start))

        val data = dashboard(repo(dashboardHandler(cal, lastRace("AAA", "BBB", "CCC", "DDD"))))

        assertFalse(data.isGpLive)
        assertEquals("fp1", data.activeOrNextSession!!.id)
        assertFalse(data.activeOrNextSession!!.isLive)
        assertEquals(fp1Start.truncatedTo(java.time.temporal.ChronoUnit.SECONDS), data.targetSessionTime)
    }

    @Test
    fun dashboard_afterEverySession_pointsToTheLastOne() = runBlocking {
        val now = Instant.now()
        // Started 2.5 h ago: past its 2 h window (not live) but inside the 3 h after which the GP stops being "next".
        val cal = calendar(race(1, "Finished GP", now.minus(Duration.ofMinutes(150)), firstPracticeAt = now.minus(Duration.ofDays(2))))

        val data = dashboard(repo(dashboardHandler(cal, lastRace("AAA", "BBB", "CCC", "DDD"))))

        assertFalse(data.isGpLive)
        assertEquals("race", data.activeOrNextSession!!.id)
    }

    @Test
    fun dashboard_carriesLeadersAndTheLastRacePodium() = runBlocking {
        val now = Instant.now()
        val cal = calendar(race(1, "Next GP", now.plus(Duration.ofDays(5))))

        val data = dashboard(repo(dashboardHandler(cal, lastRace("AAA", "BBB", "CCC", "DDD"))))

        assertEquals("VER", data.driverLeader!!.code)
        assertEquals("Red Bull", data.constructorLeader!!.name)
        assertEquals("Last GP", data.lastRaceName)
        assertEquals("AAA", data.lastRaceWinner!!.code)
        assertEquals("only the podium, not the whole classification", listOf("AAA", "BBB", "CCC"), data.lastRacePodium.map { it.code })
    }

    @Test
    fun dashboard_whenEverySourceFails_stillRenders_withNothingInvented() = runBlocking {
        val data = dashboard(repo { failing })

        assertNull(data.nextGp)
        assertNull(data.activeOrNextSession)
        assertNull(data.targetSessionTime)
        assertFalse(data.isGpLive)
        assertNull(data.driverLeader)
        assertNull(data.constructorLeader)
        assertNull(data.lastRaceName)
        assertTrue(data.lastRacePodium.isEmpty())
    }

    // ---- qualifying from OpenF1 ------------------------------------------------------------------------

    private fun at(hm: String) = "2026-05-02T$hm:00+00:00"

    private val openF1Drivers = """[
        {"driver_number":4,"name_acronym":"NOR","first_name":"Lando","last_name":"Norris","team_name":"McLaren"},
        {"driver_number":1,"name_acronym":"VER","first_name":"Max","last_name":"Verstappen","team_name":"Red Bull Racing"}
    ]"""

    private val openF1Positions = """[{"driver_number":4,"position":2},{"driver_number":1,"position":1}]"""

    private val openF1Laps = """[
        {"driver_number":4,"lap_number":3,"lap_duration":80.5,"date_start":"${at("16:05")}"},
        {"driver_number":1,"lap_number":3,"lap_duration":80.0,"date_start":"${at("16:06")}"}
    ]"""

    private val openF1RaceControl = """[
        {"category":"SessionStatus","date":"${at("16:00")}","message":"SESSION STARTED","qualifying_phase":"1"},
        {"category":"SessionStatus","date":"${at("16:18")}","message":"SESSION FINISHED","qualifying_phase":"1"}
    ]"""

    private fun openF1Handler(drivers: String = openF1Drivers, jolpicaQualifying: String? = null): (String) -> Pair<HttpStatusCode, String> =
        { url ->
            when {
                url.contains("jolpi.ca") -> ok(jolpicaQualifying ?: emptyRaceTable)
                url.contains("/drivers") -> ok(drivers)
                url.contains("/position") -> ok(openF1Positions)
                url.contains("/laps") -> ok(openF1Laps)
                url.contains("/race_control") -> ok(openF1RaceControl)
                else -> ok("[]")
            }
        }

    private val grandPrix = GrandPrix(
        season = "2026", round = "5", raceName = "GP", circuitId = "c", circuitName = "C", locality = "L",
        country = "X", raceDate = "2026-05-03", raceTime = "13:00:00Z", raceInstant = null
    )

    @Test
    fun sprintShootout_isRebuiltFromOpenF1_withTheOfficialOrderAndGapsInsideThePart() = runBlocking {
        val rows = repo(openF1Handler()).getSessionResults(
            grandPrix, Session("sq", "Clasificación Sprint", "SQ", null), openF1SessionKey = 55L, forceRefresh = true
        )

        assertEquals(listOf(1, 4), rows.map { it.driverNumber })
        assertEquals(listOf(1, 2), rows.map { it.position })
        assertEquals("pole shows its lap time", "1:20.000", rows[0].timeOrGap)
        assertEquals("+0.500s", rows[1].timeOrGap)
    }

    @Test
    fun qualifying_withoutJolpicaData_fallsBackToOpenF1() = runBlocking {
        val rows = repo(openF1Handler()).getSessionResults(
            grandPrix, Session("qualy", "Clasificación", "Q", null), openF1SessionKey = 55L, forceRefresh = true
        )

        assertEquals(2, rows.size)
        assertEquals("VER", rows[0].code)
    }

    @Test
    fun qualifying_withoutJolpicaDataAndWithoutAnOpenF1Key_hasNothingHonestToShow() = runBlocking {
        val rows = repo(openF1Handler()).getSessionResults(
            grandPrix, Session("qualy", "Clasificación", "Q", null), openF1SessionKey = null, forceRefresh = true
        )

        assertTrue(rows.isEmpty())
    }

    @Test
    fun openF1Qualifying_withoutDrivers_isEmpty_notAGridOfBlanks() = runBlocking {
        val rows = repo(openF1Handler(drivers = "[]")).getSessionResults(
            grandPrix, Session("sq", "Clasificación Sprint", "SQ", null), openF1SessionKey = 55L, forceRefresh = true
        )

        assertNotNull(rows)
        assertTrue(rows.isEmpty())
    }
}
