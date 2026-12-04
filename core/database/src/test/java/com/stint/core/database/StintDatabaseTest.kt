package com.stint.core.database

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.core.model.GrandPrix
import com.stint.core.model.RaceResult
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TyreCompound
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant

/** Runs the real Room/SQLite stack in memory (Robolectric): no mocks of the persistence layer. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class StintDatabaseTest {

    private lateinit var db: StintDatabase

    @Before
    fun setUp() {
        db = StintDatabase.createInMemory(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() = db.close()

    // ---- standings ---------------------------------------------------------------------------

    private fun driver(pos: Int, id: String, headshot: String? = null, poles: Int = 0) = DriverStanding(
        position = pos, positionText = pos.toString(), points = 100f - pos, wins = 3 - pos.coerceAtMost(3),
        driverId = id, permanentNumber = "$pos", code = id.take(3).uppercase(), givenName = "G$pos",
        familyName = "F$pos", nationality = "Spanish", constructorId = "ferrari", constructorName = "Ferrari",
        poles = poles, headshotUrl = headshot
    )

    @Test
    fun driverStandings_roundTrip_orderedByPosition() {
        db.driverStandingsDao.insertAll(listOf(driver(3, "c"), driver(1, "a", "https://x/a.png", poles = 2), driver(2, "b")))

        val all = db.driverStandingsDao.getAll()

        assertEquals(listOf("a", "b", "c"), all.map { it.driverId })
        assertEquals("https://x/a.png", all[0].headshotUrl)
        assertEquals(2, all[0].poles)
        assertNull(all[1].headshotUrl)
        assertEquals(99f, all[0].points, 0.001f)
    }

    @Test
    fun driverStandings_insertReplacesEverything_andEmptyNeverWipes() {
        db.driverStandingsDao.insertAll(listOf(driver(1, "a"), driver(2, "b")))
        db.driverStandingsDao.insertAll(listOf(driver(1, "z")))
        assertEquals(listOf("z"), db.driverStandingsDao.getAll().map { it.driverId })

        db.driverStandingsDao.insertAll(emptyList())
        assertEquals("an empty response must not erase valid cached data", 1, db.driverStandingsDao.getAll().size)
    }

    @Test
    fun constructorStandings_roundTrip() {
        db.constructorStandingsDao.insertAll(
            listOf(
                ConstructorStanding(2, "2", 80f, 1, "mercedes", "Mercedes", "German", 1, null),
                ConstructorStanding(1, "1", 90f, 2, "ferrari", "Ferrari", "Italian", 3, "https://x/f.png")
            )
        )
        val all = db.constructorStandingsDao.getAll()
        assertEquals(listOf("ferrari", "mercedes"), all.map { it.constructorId })
        assertEquals("https://x/f.png", all[0].logoUrl)
        assertEquals(3, all[0].poles)
    }

    // ---- calendar ----------------------------------------------------------------------------

    private fun gp(round: String, date: String, sessions: List<Session> = emptyList()) = GrandPrix(
        season = "2026", round = round, raceName = "GP $round", circuitId = "c$round", circuitName = "Circuit $round",
        locality = "L", country = "C", raceDate = date, raceTime = "13:00:00Z",
        raceInstant = Instant.parse("${date}T13:00:00Z"), sessions = sessions
    )

    @Test
    fun calendar_roundTrip_withSessionsInOriginalOrder_andOrderedByRaceDate() {
        val fp1 = Session("fp1", "Práctica 1", "FP1", Instant.parse("2026-03-27T01:30:00Z"))
        val q = Session("qualifying", "Clasificación", "Q", Instant.parse("2026-03-28T05:00:00Z"), isCompleted = true)
        val race = Session("race", "Carrera", "R", null, isLive = true)
        db.grandPrixDao.insertAll(listOf(gp("2", "2026-04-05"), gp("1", "2026-03-29", listOf(fp1, q, race))))

        val all = db.grandPrixDao.getAll()

        assertEquals(listOf("1", "2"), all.map { it.round })
        val first = all[0]
        assertEquals(listOf("fp1", "qualifying", "race"), first.sessions.map { it.id })
        assertEquals(Instant.parse("2026-03-27T01:30:00Z"), first.sessions[0].startTime)
        assertTrue(first.sessions[1].isCompleted)
        assertNull(first.sessions[2].startTime)
        assertTrue(first.sessions[2].isLive)
        assertEquals(Instant.parse("2026-03-29T13:00:00Z"), first.raceInstant)
        assertTrue(all[1].sessions.isEmpty())
    }

    @Test
    fun calendar_replaceDropsOldRacesAndTheirSessions() {
        val s = Session("race", "Carrera", "R", null)
        db.grandPrixDao.insertAll(listOf(gp("1", "2026-03-29", listOf(s))))
        db.grandPrixDao.insertAll(listOf(gp("7", "2026-06-01")))

        val all = db.grandPrixDao.getAll()
        assertEquals(listOf("7"), all.map { it.round })
        assertTrue(all[0].sessions.isEmpty())
    }

    // ---- last race ---------------------------------------------------------------------------

    private fun result(pos: Int, id: String, time: String? = null) = RaceResult(
        position = pos, positionText = "$pos", points = 25f - pos, number = "$pos", driverId = id, code = id.uppercase(),
        givenName = "G", familyName = "F", nationality = "N", constructorId = "c", constructorName = "C",
        status = "Finished", time = time, fastestLapTime = null
    )

    @Test
    fun lastRace_nullWhenEmpty_roundTripOtherwise() {
        assertNull(db.lastRaceSummaryDao.getLastRace())

        db.lastRaceSummaryDao.saveLastRace("Monza GP", listOf(result(2, "b"), result(1, "a", "1:20:00.000")))

        val (name, rows) = db.lastRaceSummaryDao.getLastRace()!!
        assertEquals("Monza GP", name)
        assertEquals(listOf("a", "b"), rows.map { it.driverId })
        assertEquals("1:20:00.000", rows[0].time)
    }

    @Test
    fun lastRace_blankDriverIdsNoLongerCollapseRows() {
        // Firestore documents can lack the driver id; the key is the position, so all rows survive.
        db.lastRaceSummaryDao.saveLastRace("GP", listOf(result(1, ""), result(2, ""), result(3, "")))
        assertEquals(3, db.lastRaceSummaryDao.getLastRace()!!.second.size)
    }

    // ---- session results ---------------------------------------------------------------------

    private fun row(pos: Int, number: Int, tyre: TyreCompound? = null) = SessionResultRow(
        position = pos, driverNumber = number, code = "D$number", driverName = "Driver $number",
        constructorId = "c", constructorName = "C", timeOrGap = if (pos == 1) "1:30.000" else "+0.${pos}00s",
        bestLapTime = "1:30.000", laps = 10 + pos, tyreCompound = tyre
    )

    @Test
    fun sessionResults_roundTrip_perSession_withTyreEnum() {
        db.sessionResultsDao.saveSessionResults("2026", "5", "qualifying", listOf(row(2, 44), row(1, 1, TyreCompound.SOFT)))
        db.sessionResultsDao.saveSessionResults("2026", "5", "race", listOf(row(1, 4)))

        val q = db.sessionResultsDao.getSessionResults("2026", "5", "qualifying")
        assertEquals(listOf(1, 2), q.map { it.position })
        assertEquals(TyreCompound.SOFT, q[0].tyreCompound)
        assertNull(q[1].tyreCompound)
        assertEquals(1, db.sessionResultsDao.getSessionResults("2026", "5", "race").size)
        assertTrue(db.sessionResultsDao.getSessionResults("2026", "5", "fp1").isEmpty())
    }

    @Test
    fun sessionResults_saveReplacesOnlyThatSession_andEmptyIsIgnored() {
        db.sessionResultsDao.saveSessionResults("2026", "5", "race", listOf(row(1, 4), row(2, 81)))
        db.sessionResultsDao.saveSessionResults("2026", "5", "qualifying", listOf(row(1, 1)))

        db.sessionResultsDao.saveSessionResults("2026", "5", "race", listOf(row(1, 99)))
        assertEquals(listOf(99), db.sessionResultsDao.getSessionResults("2026", "5", "race").map { it.driverNumber })
        assertEquals(1, db.sessionResultsDao.getSessionResults("2026", "5", "qualifying").size)

        db.sessionResultsDao.saveSessionResults("2026", "5", "race", emptyList())
        assertEquals(1, db.sessionResultsDao.getSessionResults("2026", "5", "race").size)
    }

    @Test
    fun sessionResults_duplicateDriverNumbersDoNotCollapseRows() {
        // Two rows may carry the same (fallback) number; positions are the key, so none is lost.
        db.sessionResultsDao.saveSessionResults("2026", "1", "fp1", listOf(row(1, 7), row(2, 7), row(3, 7)))
        assertEquals(3, db.sessionResultsDao.getSessionResults("2026", "1", "fp1").size)
    }

    @Test
    fun sessionResults_clearFilters() {
        db.sessionResultsDao.saveSessionResults("2026", "1", "race", listOf(row(1, 1)))
        db.sessionResultsDao.saveSessionResults("2026", "1", "fp1", listOf(row(1, 1)))
        db.sessionResultsDao.saveSessionResults("2026", "2", "race", listOf(row(1, 1)))
        db.sessionResultsDao.saveSessionResults("2025", "1", "race", listOf(row(1, 1)))

        db.sessionResultsDao.clear("2026", "1", "race")
        assertTrue(db.sessionResultsDao.getSessionResults("2026", "1", "race").isEmpty())
        assertEquals(1, db.sessionResultsDao.getSessionResults("2026", "1", "fp1").size)

        db.sessionResultsDao.clear("2026", "1")
        assertTrue(db.sessionResultsDao.getSessionResults("2026", "1", "fp1").isEmpty())
        assertEquals(1, db.sessionResultsDao.getSessionResults("2026", "2", "race").size)

        db.sessionResultsDao.clear("2026")
        assertTrue(db.sessionResultsDao.getSessionResults("2026", "2", "race").isEmpty())
        assertEquals(1, db.sessionResultsDao.getSessionResults("2025", "1", "race").size)

        db.sessionResultsDao.clear()
        assertTrue(db.sessionResultsDao.getSessionResults("2025", "1", "race").isEmpty())
    }

    // ---- cache metadata ----------------------------------------------------------------------

    @Test
    fun cacheMetadata_freshExpiredMissingAndClockSkew() {
        val dao = db.cacheMetadataDao
        assertFalse("never synced", dao.isCacheValid("k", nowMillis = 1_000L))

        dao.updateSync("k", ttlMillis = 1_000L, nowMillis = 10_000L)
        assertTrue(dao.isCacheValid("k", nowMillis = 10_500L))
        assertFalse("expired", dao.isCacheValid("k", nowMillis = 11_000L))
        assertFalse("clock moved backwards", dao.isCacheValid("k", nowMillis = 9_000L))

        dao.updateSync("k", ttlMillis = 5_000L, nowMillis = 20_000L)
        assertTrue("sync record is replaced", dao.isCacheValid("k", nowMillis = 24_000L))

        dao.invalidate("k")
        assertFalse(dao.isCacheValid("k", nowMillis = 20_001L))
    }

    // ---- race documents ----------------------------------------------------------------------

    @Test
    fun raceDocuments_roundTripTheClassification_perSeasonAndRound() {
        val result = PastRaceResult(
            position = 1, positionText = "1", points = 25f, driverId = "norris", permanentNumber = "1",
            driverCode = "NOR", givenName = "Lando", familyName = "Norris", fullName = "Lando Norris",
            constructorId = "mclaren", constructorName = "McLaren", grid = 3, laps = 57, status = "Finished",
            time = "1:30:00.000", fastestLapRank = 1, fastestLapTime = "1:20.000"
        )
        val race = PastRace(
            season = "2026", round = 4, raceName = "Miami GP", circuitId = "miami", circuitName = "Miami",
            country = "USA", locality = "Miami", date = "2026-05-03", resultsCount = 1, results = listOf(result)
        )

        db.raceDocumentsDao.saveClassification(race)
        db.raceDocumentsDao.saveClassification(race.copy(results = emptyList()))

        assertEquals("an empty answer never replaces a stored one", race, db.raceDocumentsDao.getClassification("2026", 4))
        assertNull(db.raceDocumentsDao.getClassification("2026", 5))
        assertNull(db.raceDocumentsDao.getLapData("2026", 4))
    }
}
