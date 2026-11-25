package com.stint.core.data.repository

import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.PastRace
import com.stint.core.model.SectorColor
import com.stint.core.model.SessionResultRow
import com.stint.core.model.SessionType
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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * How a live snapshot is assembled from the OpenF1 endpoints (drivers, laps, intervals, stints,
 * weather, race control, session, position). Each endpoint is faked by path with a [MockEngine];
 * the rate limiter is disabled so the 8 requests do not take real time.
 */
class F1RepositoryLiveSessionTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val text = headersOf(HttpHeaders.ContentType, "text/plain")

    private val noPastRaces = object : PastRacesDataSource {
        override suspend fun getPastRaces(season: String, forceRefresh: Boolean): List<PastRace> = emptyList()
        override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean): PastRace? = null
    }

    /** [bodies] maps an OpenF1 path segment ("drivers", "laps"…) to its JSON; anything else is `[]`. [failing] answers 429. */
    private fun repo(bodies: Map<String, String>, failing: Set<String> = emptySet()): F1RepositoryImpl {
        val engine = MockEngine { request ->
            val segment = request.url.encodedPath.substringAfterLast('/')
            when {
                segment in failing -> respond("Too Many Requests", HttpStatusCode.TooManyRequests, text)
                else -> respond(bodies[segment] ?: "[]", HttpStatusCode.OK, json)
            }
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        return F1RepositoryImpl(
            JolpicaApi(client),
            OpenF1Api(client, RateLimiter(0)),
            databaseProvider = { null },
            pastRacesDataSource = noPastRaces
        )
    }

    private val twoDrivers = """[
        {"driver_number":4,"name_acronym":"NOR","first_name":"Lando","last_name":"Norris","team_name":"McLaren"},
        {"driver_number":1,"name_acronym":"VER","first_name":"Max","last_name":"Verstappen","team_name":"Red Bull Racing"}
    ]"""

    private fun session(name: String, type: String) =
        """[{"session_key":77,"session_name":"$name","session_type":"$type"}]"""

    @Test
    fun withoutDrivers_failsLoudly_insteadOfShowingAnEmptyGrid() = runBlocking {
        try {
            repo(mapOf("sessions" to session("Race", "Race"))).getLiveSessionData(77L)
            fail("A session with no drivers has nothing to show: it must be an error")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("77"))
        }
        Unit
    }

    @Test
    fun optionalEndpointsFailing_stillBuildTheSnapshot_withNullsNotInventedValues() = runBlocking {
        val data = repo(
            bodies = mapOf("drivers" to twoDrivers, "sessions" to session("Race", "Race")),
            failing = setOf("laps", "intervals", "stints", "weather", "race_control", "position")
        ).getLiveSessionData(77L)

        assertEquals(2, data.drivers.size)
        assertNull("no weather sample => no weather", data.weather)
        data.drivers.forEach {
            assertNull(it.lastLapTime)
            assertNull(it.bestLapTime)
            assertNull(it.s1Time)
            assertEquals(SectorColor.INACTIVE, it.s1Color)
        }
        assertEquals(LiveTimingStatus.GREEN, data.raceStatus)
        assertTrue(data.raceControl.isEmpty())
    }

    @Test
    fun race_ordersByOfficialPosition_andLeaderIsMarkedLeader() = runBlocking {
        val data = repo(
            mapOf(
                "drivers" to twoDrivers,
                "sessions" to session("Race", "Race"),
                // Verstappen (1) leads even though he is listed second.
                "position" to """[
                    {"driver_number":4,"position":2},{"driver_number":1,"position":1}
                ]""",
                "intervals" to """[
                    {"driver_number":1,"gap_to_leader":0.0,"interval":0.0},
                    {"driver_number":4,"gap_to_leader":3.2,"interval":3.2}
                ]"""
            )
        ).getLiveSessionData(77L)

        assertEquals(SessionType.RACE, data.sessionType)
        assertEquals(listOf(1, 4), data.drivers.map { it.driverNumber })
        assertEquals("LEADER", data.drivers[0].gapToLeader)
        assertEquals("+3.200s", data.drivers[1].gapToLeader)
        assertEquals("+3.200s", data.drivers[1].intervalToAhead)
    }

    @Test
    fun race_currentLapIsTheLeadersLap_andTotalLapsIsNeverInvented() = runBlocking {
        val data = repo(
            mapOf(
                "drivers" to twoDrivers,
                "sessions" to session("Race", "Race"),
                "laps" to """[
                    {"driver_number":1,"lap_number":11,"lap_duration":92.1},
                    {"driver_number":1,"lap_number":12,"lap_duration":91.9}
                ]"""
            )
        ).getLiveSessionData(77L)

        assertEquals(12, data.currentLap)
        assertNull("OpenF1 does not provide the total laps: do not guess one", data.totalLaps)
    }

    @Test
    fun practice_ordersByBestLap_ignoresPitOutLaps_andShowsGaps() = runBlocking {
        val data = repo(
            mapOf(
                "drivers" to twoDrivers,
                "sessions" to session("Practice 1", "Practice"),
                "laps" to """[
                    {"driver_number":4,"lap_number":3,"lap_duration":80.500},
                    {"driver_number":1,"lap_number":2,"lap_duration":70.000,"is_pit_out_lap":true},
                    {"driver_number":1,"lap_number":4,"lap_duration":80.000}
                ]"""
            )
        ).getLiveSessionData(77L)

        assertEquals(SessionType.PRACTICE, data.sessionType)
        // Verstappen's 70.000 is a pit-out lap: his best valid lap is 80.000, still ahead of Norris.
        assertEquals(listOf(1, 4), data.drivers.map { it.driverNumber })
        assertEquals("1:20.000", data.drivers[0].bestLapTime)
        assertEquals("+0.500s", data.drivers[1].gapToLeader)
        assertNull("practice has no race lap counter", data.currentLap)
    }

    @Test
    fun driverWithoutAValidLap_isMarkedNoTime() = runBlocking {
        val data = repo(
            mapOf(
                "drivers" to twoDrivers,
                "sessions" to session("Practice 1", "Practice"),
                "laps" to """[{"driver_number":1,"lap_number":2,"lap_duration":80.0}]"""
            )
        ).getLiveSessionData(77L)

        assertEquals(1, data.drivers[0].driverNumber)
        assertEquals(SessionResultRow.NO_TIME, data.drivers[1].gapToLeader)
    }

    @Test
    fun raceControl_decidesTheFlagStatus() = runBlocking {
        suspend fun status(vararg events: String) = repo(
            mapOf(
                "drivers" to twoDrivers,
                "sessions" to session("Race", "Race"),
                "race_control" to "[${events.joinToString(",")}]"
            )
        ).getLiveSessionData(77L).raceStatus
        val red = """{"flag":"RED","message":"RED FLAG"}"""
        val sc = """{"message":"SAFETY CAR DEPLOYED"}"""
        val scEnding = """{"message":"SAFETY CAR IN THIS LAP - ENDING"}"""
        val vsc = """{"message":"VIRTUAL SAFETY CAR DEPLOYED"}"""
        val chequered = """{"flag":"CHEQUERED","message":"CHEQUERED FLAG"}"""

        assertEquals(LiveTimingStatus.RED, status(red))
        assertEquals(LiveTimingStatus.SAFETY_CAR, status(sc))
        assertEquals(LiveTimingStatus.GREEN, status(scEnding))
        assertEquals(LiveTimingStatus.VIRTUAL_SAFETY_CAR, status(vsc))
        assertEquals(LiveTimingStatus.CHEQUERED, status(red, chequered))
    }

    @Test
    fun sectorBests_arePurple_andLatestRealWeatherIsUsed() = runBlocking {
        val data = repo(
            mapOf(
                "drivers" to twoDrivers,
                "sessions" to session("Race", "Race"),
                "laps" to """[
                    {"driver_number":4,"lap_number":5,"lap_duration":90.0,"duration_sector_1":25.100,"duration_sector_2":30.000,"duration_sector_3":34.900},
                    {"driver_number":1,"lap_number":5,"lap_duration":90.5,"duration_sector_1":25.500,"duration_sector_2":29.800,"duration_sector_3":35.200}
                ]""",
                "weather" to """[
                    {"air_temperature":20.0,"track_temperature":30.0,"rainfall":0},
                    {"air_temperature":22.5,"track_temperature":35.0,"humidity":40.0,"rainfall":1,"wind_speed":2.5}
                ]"""
            )
        ).getLiveSessionData(77L)

        val nor = data.drivers.first { it.code == "NOR" }
        val ver = data.drivers.first { it.code == "VER" }
        assertEquals(SectorColor.PURPLE, nor.s1Color)   // 25.100 is the session best of S1
        assertEquals(SectorColor.GREEN, nor.s2Color)    // Verstappen has the best S2
        assertEquals(SectorColor.PURPLE, ver.s2Color)

        val weather = data.weather!!
        assertEquals(22.5f, weather.airTemp!!, 0.001f)
        assertTrue("rainfall > 0 means it is raining", weather.rainfall)
    }
}
