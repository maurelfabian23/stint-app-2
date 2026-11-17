package com.stint.feature.livetiming

import com.stint.core.common.result.Result
import com.stint.core.model.CarTelemetry
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.LiveSessionData
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.RaceResult
import com.stint.core.model.RealtimeConnectionState
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import com.stint.core.network.dto.OpenF1SessionDto
import com.stint.core.network.repository.F1Repository
import com.stint.core.network.repository.LiveTimingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Deterministic (virtual time, no real delays) regression tests for phase 1 fixes in
 * [LiveTimingViewModel]: reload loop, leaked live stream and off-screen streaming.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveTimingViewModelRegressionTest {

    private fun grandPrix(vararg sessions: Session) = GrandPrix(
        season = "2026",
        round = "1",
        raceName = "Test Grand Prix",
        circuitId = "albert_park",
        circuitName = "Test Circuit",
        locality = "Town",
        country = "Australia",
        raceDate = "2026-03-29",
        raceTime = "05:00:00Z",
        raceInstant = sessions.lastOrNull()?.startTime,
        sessions = sessions.toList()
    )

    private fun ago(unit: ChronoUnit, amount: Long): Instant = Instant.now().minus(amount, unit)

    private val driver = DriverLiveTiming(
        position = 1, driverNumber = 4, code = "NOR", firstName = "Lando", familyName = "Norris",
        constructorId = "mclaren", constructorName = "McLaren", gapToLeader = "LEADER", intervalToAhead = "-",
        lastLapTime = "1:20.1", bestLapTime = "1:19.8", s1Time = "23.4", s2Time = "28.1", s3Time = "28.3"
    )

    private fun snapshot(finished: Boolean, withDriver: Boolean = false) = LiveSessionData(
        sessionKey = 0L,
        sessionName = "Carrera",
        raceStatus = if (finished) LiveTimingStatus.CHEQUERED else LiveTimingStatus.GREEN,
        lapOrTimeString = "",
        weather = null,
        drivers = if (withDriver) listOf(driver) else emptyList(),
        carPositions = emptyMap(),
        raceControl = emptyList()
    )

    private class ScheduleRepo(private val gp: GrandPrix) : F1Repository {
        var nextGpCalls = 0
        override fun getHomeDashboardStream(): Flow<Result<HomeDashboardData>> = emptyFlow()
        override fun getDriverStandingsStream(): Flow<Result<List<DriverStanding>>> = emptyFlow()
        override fun getConstructorStandingsStream(): Flow<Result<List<ConstructorStanding>>> = emptyFlow()
        override suspend fun getDriverStandings(forceRefresh: Boolean): List<DriverStanding> = emptyList()
        override suspend fun getConstructorStandings(forceRefresh: Boolean): List<ConstructorStanding> = emptyList()
        override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix {
            nextGpCalls++
            return gp
        }
        override suspend fun getSeasonCalendar(forceRefresh: Boolean): List<GrandPrix> = listOf(gp)
        override fun getSeasonCalendarStream(): Flow<Result<List<GrandPrix>>> = emptyFlow()
        override suspend fun getDriverLeader(): DriverStanding? = null
        override suspend fun getConstructorLeader(): ConstructorStanding? = null
        override suspend fun getLastRaceSummary(forceRefresh: Boolean): Pair<String, List<RaceResult>>? = null
        override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData =
            error("not used: the live repository serves snapshots")
        override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> = emptyList()
        override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? = null
        override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> = emptyList()
        override suspend fun getLatestOpenF1Session(): OpenF1SessionDto? = null
    }

    private inner class FakeLive(
        private val finished: Boolean,
        private val resultsFail: Boolean = false,
        private val telemetryFails: Boolean = false,
        private val withDriver: Boolean = false,
        private val radios: List<TeamRadioClip> = emptyList()
    ) : LiveTimingRepository {
        var started = false
        var stopCalled = false
        var closeCalled = false
        override val connectionState: Flow<RealtimeConnectionState> =
            MutableStateFlow(RealtimeConnectionState.CONNECTED)
        override val liveSessionDataStream: Flow<LiveSessionData> = MutableSharedFlow()

        override suspend fun startRealtimeStreaming(sessionKey: Long) {
            started = true
        }

        override fun stopRealtimeStreaming() {
            stopCalled = true
        }

        override fun close() {
            closeCalled = true
            stopRealtimeStreaming()
        }

        override suspend fun getLiveSessionSnapshot(sessionKey: Long): LiveSessionData = snapshot(finished, withDriver)
        override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? {
            if (telemetryFails) error("telemetry unavailable")
            return null
        }
        override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> = radios
        override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> {
            if (resultsFail) throw java.io.IOException("OpenF1 rate limited")
            return emptyList()
        }
    }

    /** A scope driven by the test's virtual clock (backgroundScope is not advanced by advanceUntilIdle). */
    private fun TestScope.viewModelScope() =
        CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))

    private fun callOnCleared(vm: LiveTimingViewModel) {
        LiveTimingViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
    }

    @Test
    fun noUpcomingSession_doesNotTriggerReloadLoop() = runTest {
        // Race "in progress" per the schedule, but the live feed already shows the chequered flag and
        // no session is left to wait for: the countdown target is null. That used to report
        // "finished" instantly, reload, schedule another null countdown, and so on forever.
        val gp = grandPrix(
            Session("fp1", "Práctica Libre 1", "PL1", ago(ChronoUnit.DAYS, 2)),
            Session("race", "Carrera", "CARR", ago(ChronoUnit.MINUTES, 30))
        )
        val repo = ScheduleRepo(gp)
        val vm = LiveTimingViewModel(repo, FakeLive(finished = true), viewModelScope())

        advanceUntilIdle()

        assertEquals("exactly one load, no reload loop", 1, repo.nextGpCalls)
        assertTrue(vm.uiState.value is LiveTimingUiState.InterSession)
    }

    @Test
    fun onCleared_stopsStreamAndClosesRepository_evenIfViewModelScopeIsAlreadyCancelled() = runTest {
        val gp = grandPrix(Session("race", "Carrera", "CARR", ago(ChronoUnit.DAYS, 1)))
        val live = FakeLive(finished = true)
        val scope = viewModelScope()
        val vm = LiveTimingViewModel(ScheduleRepo(gp), live, scope)

        // In production viewModelScope is cancelled BEFORE onCleared() runs.
        scope.cancel()
        callOnCleared(vm)

        assertTrue("live stream must be stopped", live.stopCalled)
        assertTrue("repository resources must be released", live.closeCalled)
    }

    @Test
    fun offscreenPage_doesNotOpenLiveStream_untilItBecomesVisible() = runTest {
        val gp = grandPrix(Session("race", "Carrera", "CARR", ago(ChronoUnit.MINUTES, 10)))
        val live = FakeLive(finished = false)
        val vm = LiveTimingViewModel(ScheduleRepo(gp), live, viewModelScope())

        // The pager pre-composes adjacent pages: the page is composed but not on screen.
        vm.setPageVisible(false)
        advanceUntilIdle()

        assertTrue(vm.uiState.value is LiveTimingUiState.LiveSession)
        assertFalse("no socket while the page is off-screen", live.started)

        vm.setPageVisible(true)
        advanceUntilIdle()
        assertTrue("stream starts once the page is visible", live.started)
    }

    @Test
    fun sessionResultsFailure_keepsTheScreen_andReportsTheError() = runTest {
        val gp = grandPrix(
            Session("fp1", "Práctica Libre 1", "PL1", ago(ChronoUnit.DAYS, 2)),
            Session("race", "Carrera", "CARR", Instant.now().plus(2, ChronoUnit.DAYS))
        )
        val scope = viewModelScope()
        val vm = LiveTimingViewModel(ScheduleRepo(gp), FakeLive(finished = true, resultsFail = true), scope)

        // runCurrent, not advanceUntilIdle: a countdown to the next session is pending and it reads the
        // real clock, so "advance until idle" would spin through virtual time forever.
        runCurrent()

        val state = vm.uiState.value
        assertTrue("a failed results fetch must not take the whole screen down", state is LiveTimingUiState.InterSession)
        state as LiveTimingUiState.InterSession
        assertTrue(state.selectedSessionResults.isEmpty())
        assertNotNull("the failure must be reported, not shown as 'no results yet'", state.resultsError)

        // The pending countdown would otherwise be drained by runTest on exit (it reads the real clock).
        scope.cancel()
    }

    @Test
    fun noOfficialSchedule_showsAnError_insteadOfInventedSessions() = runTest {
        val vm = LiveTimingViewModel(ScheduleRepo(grandPrix()), FakeLive(finished = true), viewModelScope())

        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state is LiveTimingUiState.Error)
        assertTrue((state as LiveTimingUiState.Error).message.contains("Test Grand Prix"))
    }

    @Test
    fun telemetryFailure_doesNotHideTheRadios() = runTest {
        val clip = TeamRadioClip(4, "https://example.com/r.mp3", "2026-01-01T10:00:00", null)
        val gp = grandPrix(Session("race", "Carrera", "CARR", ago(ChronoUnit.MINUTES, 10)))
        val live = FakeLive(finished = false, telemetryFails = true, withDriver = true, radios = listOf(clip))
        val vm = LiveTimingViewModel(ScheduleRepo(gp), live, viewModelScope())
        advanceUntilIdle()

        vm.selectDriver(driver)
        advanceUntilIdle()

        val state = vm.uiState.value as LiveTimingUiState.LiveSession
        assertEquals(listOf(clip), state.selectedDriverRadios)
    }
}
