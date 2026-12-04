package com.stint.core.data.repository

import com.stint.core.common.result.Result
import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors

/**
 * [IoDispatchedF1Repository] must delegate every call unchanged and run it on its own dispatcher
 * (so SQLite work never blocks the thread that collects the ViewModel's flows).
 */
class IoDispatchedF1RepositoryTest {

    private val executor = Executors.newSingleThreadExecutor { Thread(it, IO_THREAD) }
    private val fake = RecordingF1Repository()
    private val repo = IoDispatchedF1Repository(fake, executor.asCoroutineDispatcher())

    @After
    fun tearDown() {
        executor.shutdownNow()
    }

    private val grandPrix = GrandPrix(
        season = "2026", round = "5", raceName = "Monaco Grand Prix", circuitId = "monaco",
        circuitName = "Circuit de Monaco", locality = "Monte-Carlo", country = "Monaco",
        raceDate = "2026-05-24", raceTime = null, raceInstant = null
    )
    private val session = Session(id = "race", name = "Race", shortName = "R", startTime = null)

    @Test
    fun suspendCalls_areDelegatedWithTheirArguments_andRunOnTheIoDispatcher() = runBlocking {
        repo.getDriverStandings(forceRefresh = true)
        repo.getConstructorStandings(forceRefresh = false)
        repo.getNextGrandPrix(forceRefresh = true)
        repo.getSeasonCalendar(forceRefresh = true)
        repo.getDriverLeader()
        repo.getConstructorLeader()
        repo.getLastRaceSummary(forceRefresh = true)
        repo.getPastRaces(season = "2025", forceRefresh = true)
        repo.getPastRace(round = 3, season = "2025", forceRefresh = false)
        repo.getCompletedWeekends(season = "2024", forceRefresh = true)
        repo.getRaceClassification(round = 4, season = "2026", forceRefresh = true)
        repo.getWeekendSessionKeys(grandPrix)
        repo.getLapChart(round = 6, season = "2026", forceRefresh = false)
        repo.getCircuitOutline("monaco")
        repo.getLiveSessionData(77L)
        repo.getSessionResults(grandPrix, session, openF1SessionKey = 88L, forceRefresh = true)
        repo.getSessionResults(99L)
        repo.getDriverTelemetry(77L, 4)
        repo.getDriverRadios(77L, 4)
        repo.getLatestSession()
        repo.getSessions(countryName = "Monaco", year = 2026)

        assertEquals(
            listOf(
                "getDriverStandings:true",
                "getConstructorStandings:false",
                "getNextGrandPrix:true",
                "getSeasonCalendar:true",
                "getDriverLeader",
                "getConstructorLeader",
                "getLastRaceSummary:true",
                "getPastRaces:2025:true",
                "getPastRace:3:2025:false",
                "getCompletedWeekends:2024:true",
                "getRaceClassification:4:2026:true",
                "getWeekendSessionKeys:5",
                "getLapChart:6:2026:false",
                "getCircuitOutline:monaco",
                "getLiveSessionData:77",
                "getSessionResults:5:race:88:true",
                "getSessionResults:99",
                "getDriverTelemetry:77:4",
                "getDriverRadios:77:4",
                "getLatestSession",
                "getSessions:Monaco:2026"
            ),
            fake.callNames()
        )
        assertTrue("every call must run on the io thread", fake.calls.all { it.second.startsWith(IO_THREAD) })
    }

    @Test
    fun suspendCalls_returnWhatTheDelegateReturns() = runBlocking {
        assertEquals("2026", repo.getCurrentSeason())
        assertEquals("Monaco", repo.getLastRaceSummary()!!.first)
        assertEquals(9L, repo.getLatestSession()!!.sessionKey)
        assertNull(repo.getNextGrandPrix())
        assertTrue(repo.getDriverStandings().isEmpty())
        assertEquals(fake.liveData, repo.getLiveSessionData(1L))
    }

    @Test
    fun streams_areCollectedOnTheIoDispatcher() = runBlocking {
        val home = repo.getHomeDashboardStream().first()
        val drivers = repo.getDriverStandingsStream().first()
        val constructors = repo.getConstructorStandingsStream().first()
        val calendar = repo.getSeasonCalendarStream().first()

        listOf(home, drivers, constructors, calendar).forEach { assertTrue(it is Result.Success<*>) }
        assertEquals(
            listOf(
                "getHomeDashboardStream",
                "getDriverStandingsStream",
                "getConstructorStandingsStream",
                "getSeasonCalendarStream"
            ),
            fake.callNames()
        )
        assertTrue("the upstream of each stream runs on the io thread", fake.calls.all { it.second.startsWith(IO_THREAD) })
    }

    @Test
    fun delegateErrors_propagateToTheCaller() = runBlocking {
        fake.liveDataError = IllegalStateException("boom")
        try {
            repo.getLiveSessionData(1L)
            org.junit.Assert.fail("the delegate's exception must not be swallowed")
        } catch (e: IllegalStateException) {
            assertEquals("boom", e.message)
        }
        Unit
    }

    private companion object {
        const val IO_THREAD = "io-test-thread"
    }
}
