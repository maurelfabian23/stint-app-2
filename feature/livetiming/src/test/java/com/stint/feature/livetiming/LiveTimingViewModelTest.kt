package com.stint.feature.livetiming

import com.stint.core.model.CarPositionPoint
import com.stint.core.model.CarTelemetry
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.LiveSessionData
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.RaceResult
import com.stint.core.model.SectorColor
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import com.stint.core.model.TrackWeather
import com.stint.core.model.TyreCompound
import com.stint.core.network.dto.OpenF1SessionDto
import com.stint.core.model.RealtimeConnectionState
import com.stint.core.network.repository.F1Repository
import com.stint.core.network.repository.LiveTimingRepository
import com.stint.feature.livetiming.component.getCircuitTechnicalSpecs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class LiveTimingViewModelTest {

    private val fakeGrandPrix = GrandPrix(
        season = "2026",
        round = "1",
        raceName = "Australian Grand Prix",
        circuitId = "albert_park",
        circuitName = "Albert Park Circuit",
        locality = "Melbourne",
        country = "Australia",
        raceDate = "2026-03-29",
        raceTime = "05:00:00Z",
        raceInstant = Instant.parse("2026-03-29T05:00:00Z"),
        sessions = listOf(
            Session("fp1", "Práctica Libre 1", "PL1", Instant.parse("2026-03-27T01:30:00Z")),
            Session("fp2", "Práctica Libre 2", "PL2", Instant.parse("2026-03-27T05:00:00Z")),
            Session("fp3", "Práctica Libre 3", "PL3", Instant.parse("2026-03-28T01:30:00Z")),
            Session("qualifying", "Clasificación", "CLAS", Instant.parse("2026-03-28T05:00:00Z")),
            Session("race", "Carrera", "CARR", Instant.parse("2026-03-29T05:00:00Z"))
        )
    )

    private val fakeRepo = object : F1Repository {
        override fun getHomeDashboardStream(): Flow<com.stint.core.common.result.Result<HomeDashboardData>> = emptyFlow()
        override fun getDriverStandingsStream(): Flow<com.stint.core.common.result.Result<List<DriverStanding>>> = emptyFlow()
        override fun getConstructorStandingsStream(): Flow<com.stint.core.common.result.Result<List<ConstructorStanding>>> = emptyFlow()
        override suspend fun getDriverStandings(forceRefresh: Boolean): List<DriverStanding> = emptyList()
        override suspend fun getConstructorStandings(forceRefresh: Boolean): List<ConstructorStanding> = emptyList()
        override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix = fakeGrandPrix
        override suspend fun getSeasonCalendar(forceRefresh: Boolean): List<GrandPrix> = listOf(fakeGrandPrix)
        override fun getSeasonCalendarStream(): Flow<com.stint.core.common.result.Result<List<GrandPrix>>> = emptyFlow()
        override suspend fun getDriverLeader(): DriverStanding? = null
        override suspend fun getConstructorLeader(): ConstructorStanding? = null
        override suspend fun getLastRaceSummary(forceRefresh: Boolean): Pair<String, List<RaceResult>>? = null

        override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData {
            return LiveSessionData(
                sessionKey = 9642L,
                sessionName = "Carrera",
                raceStatus = LiveTimingStatus.GREEN,
                lapOrTimeString = "VUELTA 12 / 58",
                weather = TrackWeather(24.5f, 38.2f, 45f, false, 2.1f),
                drivers = listOf(
                    DriverLiveTiming(
                        position = 1,
                        positionDiff = 0,
                        driverNumber = 4,
                        code = "NOR",
                        firstName = "Lando",
                        familyName = "Norris",
                        constructorId = "mclaren",
                        constructorName = "McLaren",
                        gapToLeader = "LEADER",
                        intervalToAhead = "-",
                        lastLapTime = "1:20.145",
                        bestLapTime = "1:19.821",
                        s1Time = "23.410",
                        s2Time = "28.112",
                        s3Time = "28.323"
                    )
                ),
                carPositions = mapOf(
                    4 to CarPositionPoint(4, 100f, 200f, 0f, 0.4f, 0.8f)
                ),
                raceControl = emptyList()
            )
        }

        override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> {
            return listOf(
                SessionResultRow(
                    position = 1,
                    driverNumber = 4,
                    code = "NOR",
                    driverName = "Lando Norris",
                    constructorId = "mclaren",
                    constructorName = "McLaren",
                    timeOrGap = "1:19.821",
                    bestLapTime = "1:19.821",
                    laps = 24,
                    tyreCompound = TyreCompound.MEDIUM
                )
            )
        }

        override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry {
            return CarTelemetry(
                speed = 318,
                rpm = 11900,
                gear = 7,
                throttle = 1.0f,
                brake = 0.0f,
                drs = true
            )
        }

        override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> {
            return listOf(
                TeamRadioClip(
                    driverNumber = driverNumber,
                    audioUrl = "https://example.com/radio.mp3",
                    date = "14:20:00",
                    transcript = "Box this lap"
                )
            )
        }

        override suspend fun getLatestOpenF1Session(): OpenF1SessionDto {
            return OpenF1SessionDto(
                session_key = 9642L,
                session_name = "Race",
                session_type = "Race",
                date_start = "2026-03-29T14:00:00Z",
                date_end = "2026-03-29T16:00:00Z",
                meeting_key = 1250L,
                circuit_key = 10L,
                circuit_short_name = "Melbourne",
                country_code = "AUS",
                country_name = "Australia",
                location = "Albert Park",
                year = 2026,
                is_cancelled = false
            )
        }
    }

    @Test
    fun circuitTechnicalSpecs_albertPark_areCorrect() {
        val specs = getCircuitTechnicalSpecs("albert_park")
        assertEquals("5.278 km", specs.lengthKm)
        assertEquals(14, specs.turns)
        assertEquals(4, specs.drsZones)
        assertEquals("1:19.813", specs.lapRecord)
        assertEquals("Ch. Leclerc", specs.recordDriver)
    }

    @Test
    fun circuitTechnicalSpecs_fallback_isProvided() {
        val specs = getCircuitTechnicalSpecs("unknown_track_id")
        assertNotNull(specs.lengthKm)
        assertTrue(specs.turns > 0)
        assertTrue(specs.drsZones > 0)
    }

    @Test
    fun liveTimingUiState_preWeekend_structure() {
        val firstSession = fakeGrandPrix.sessions.first()
        val state = LiveTimingUiState.PreWeekend(
            grandPrix = fakeGrandPrix,
            nextSession = firstSession,
            sessionsSchedule = fakeGrandPrix.sessions
        )

        assertEquals("Australian Grand Prix", state.grandPrix.raceName)
        assertEquals("fp1", state.nextSession.id)
        assertEquals(5, state.sessionsSchedule.size)
        assertEquals(3, state.tyreCompounds.size)
    }

    @Test
    fun liveTimingUiState_interSession_structure() {
        val state = LiveTimingUiState.InterSession(
            grandPrix = fakeGrandPrix,
            nextSession = fakeGrandPrix.sessions[1],
            completedSessions = listOf(fakeGrandPrix.sessions[0]),
            selectedSessionResults = emptyList(),
            selectedSessionId = "fp1"
        )

        assertEquals("fp1", state.selectedSessionId)
        assertEquals("fp2", state.nextSession?.id)
        assertEquals(1, state.completedSessions.size)
    }

    @Test
    fun liveTimingUiState_upcomingSession_structure() {
        val schedule = fakeGrandPrix.sessions.map {
            com.stint.core.model.SessionSchedule(
                id = it.id,
                name = it.name,
                shortName = it.shortName,
                startTime = it.startTime
            )
        }
        val specs = getCircuitTechnicalSpecs(fakeGrandPrix.circuitId)
        val state = LiveTimingUiState.UpcomingSession(
            grandPrix = fakeGrandPrix,
            nextSession = schedule.first(),
            sessionsSchedule = schedule,
            circuitSpecs = specs
        )

        assertEquals("Australian Grand Prix", state.grandPrix.raceName)
        assertEquals("fp1", state.nextSession.id)
        assertEquals("fp1", state.nextSession.toSession().id)
        assertEquals("5.278 km", state.circuitSpecs.lengthKm)
    }

    @Test
    fun liveTimingUiState_liveSession_connectionStateDefault() {
        val sessionData = com.stint.core.model.LiveSessionData(
            sessionKey = 100L,
            sessionName = "Carrera",
            raceStatus = LiveTimingStatus.GREEN,
            lapOrTimeString = "VUELTA 1 / 58",
            weather = null,
            drivers = emptyList(),
            carPositions = emptyMap(),
            raceControl = emptyList()
        )
        val state = LiveTimingUiState.LiveSession(
            sessionData = sessionData,
            circuitName = "Albert Park",
            circuitId = "albert_park",
            connectionState = com.stint.core.model.RealtimeConnectionState.CONNECTED
        )

        assertEquals(com.stint.core.model.RealtimeConnectionState.CONNECTED, state.connectionState)
        assertTrue(state.isLive)
    }

    @Test
    fun realtimeConnectionState_enumCoverage() {
        assertEquals(4, com.stint.core.model.RealtimeConnectionState.values().size)
        assertTrue(com.stint.core.model.RealtimeConnectionState.values().contains(com.stint.core.model.RealtimeConnectionState.CONNECTING))
        assertTrue(com.stint.core.model.RealtimeConnectionState.values().contains(com.stint.core.model.RealtimeConnectionState.CONNECTED))
        assertTrue(com.stint.core.model.RealtimeConnectionState.values().contains(com.stint.core.model.RealtimeConnectionState.RECONNECTING))
        assertTrue(com.stint.core.model.RealtimeConnectionState.values().contains(com.stint.core.model.RealtimeConnectionState.DISCONNECTED))
    }

    private class FakeLiveTimingRepository(
        private val f1Repo: F1Repository? = null
    ) : LiveTimingRepository {
        val streamFlow = MutableSharedFlow<LiveSessionData>(replay = 1)
        val connStateFlow = MutableStateFlow(RealtimeConnectionState.CONNECTED)
        var startStreamingCalledWith: Long? = null
        var stopStreamingCalled = false

        override val connectionState: Flow<RealtimeConnectionState> = connStateFlow
        override val liveSessionDataStream: Flow<LiveSessionData> = streamFlow

        override suspend fun startRealtimeStreaming(sessionKey: Long) {
            startStreamingCalledWith = sessionKey
        }

        override suspend fun stopRealtimeStreaming() {
            stopStreamingCalled = true
        }

        override suspend fun getLiveSessionSnapshot(sessionKey: Long): LiveSessionData {
            return LiveSessionData(
                sessionKey = sessionKey,
                sessionName = "Práctica Libre 1",
                raceStatus = LiveTimingStatus.GREEN,
                lapOrTimeString = "VUELTA 10 / 58",
                weather = null,
                drivers = listOf(
                    DriverLiveTiming(
                        position = 1,
                        driverNumber = 4,
                        code = "NOR",
                        firstName = "Lando",
                        familyName = "Norris",
                        constructorId = "mclaren",
                        constructorName = "McLaren",
                        gapToLeader = "LEADER",
                        intervalToAhead = "-",
                        lastLapTime = "1:20.145",
                        bestLapTime = "1:19.821",
                        s1Time = "23.410",
                        s2Time = "28.112",
                        s3Time = "28.323",
                        telemetry = CarTelemetry(315, 11800, 7, 1f, 0f, true)
                    )
                ),
                carPositions = emptyMap(),
                raceControl = emptyList()
            )
        }

        override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? {
            return CarTelemetry(320, 11950, 7, 1f, 0f, true)
        }

        override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> {
            return listOf(TeamRadioClip(driverNumber, "https://example.com/radio.mp3", "14:20:00", "Box this lap"))
        }

        override suspend fun getSessionResults(
            grandPrix: GrandPrix,
            session: Session,
            openF1SessionKey: Long?,
            forceRefresh: Boolean
        ): List<SessionResultRow> {
            return f1Repo?.getSessionResults(grandPrix, session, openF1SessionKey, forceRefresh)
                ?: getSessionResults(openF1SessionKey ?: 0L)
        }

        override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> {
            return f1Repo?.getSessionResults(sessionKey) ?: emptyList()
        }
    }

    @Test
    fun liveTimingViewModel_initialization_setsUpUpcomingSession_whenNoLiveActive() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
        val fakeLiveRepo = FakeLiveTimingRepository()
        val viewModel = LiveTimingViewModel(
            repository = fakeRepo,
            liveTimingRepository = fakeLiveRepo,
            coroutineScope = testScope
        )

        // Allow coroutines in init to execute
        kotlinx.coroutines.delay(200)

        val state = viewModel.uiState.value
        // Because fakeGrandPrix sessions are in the future or past, state transitions from Loading
        assertTrue(state !is LiveTimingUiState.Loading)
    }

    @Test
    fun liveTimingViewModel_lifecycle_pauseAndResume() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
        val fakeLiveRepo = FakeLiveTimingRepository()
        val viewModel = LiveTimingViewModel(
            repository = fakeRepo,
            liveTimingRepository = fakeLiveRepo,
            coroutineScope = testScope
        )

        kotlinx.coroutines.delay(100)

        viewModel.onLifecyclePause()
        kotlinx.coroutines.delay(50)
        assertTrue(fakeLiveRepo.stopStreamingCalled)

        viewModel.onLifecycleResume()
        kotlinx.coroutines.delay(50)
    }

    @Test
    fun liveTimingViewModel_driverSelection_updatesState() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
        val fakeLiveRepo = FakeLiveTimingRepository()
        val viewModel = LiveTimingViewModel(
            repository = fakeRepo,
            liveTimingRepository = fakeLiveRepo,
            coroutineScope = testScope
        )

        val testDriver = DriverLiveTiming(
            position = 1,
            driverNumber = 4,
            code = "NOR",
            firstName = "Lando",
            familyName = "Norris",
            constructorId = "mclaren",
            constructorName = "McLaren",
            gapToLeader = "LEADER",
            intervalToAhead = "-",
            lastLapTime = "1:20.145",
            bestLapTime = "1:19.821",
            s1Time = "23.410",
            s2Time = "28.112",
            s3Time = "28.323"
        )

        viewModel.selectDriver(testDriver)
        viewModel.dismissDriverDetails()
    }

    @Test
    fun liveTimingViewModel_refresh_preservesSelectedSessionId() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
        val pastSessionsGp = fakeGrandPrix.copy(
            sessions = listOf(
                Session("fp1", "Práctica Libre 1", "PL1", Instant.now().minus(java.time.Duration.ofHours(5))),
                Session("fp2", "Práctica Libre 2", "PL2", Instant.now().minus(java.time.Duration.ofHours(2))),
                Session("fp3", "Práctica Libre 3", "PL3", Instant.now().plus(java.time.Duration.ofHours(10))),
                Session("qualifying", "Clasificación", "CLAS", Instant.now().plus(java.time.Duration.ofHours(14))),
                Session("race", "Carrera", "CARR", Instant.now().plus(java.time.Duration.ofDays(1)))
            )
        )
        val localRepo = object : F1Repository by fakeRepo {
            override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix = pastSessionsGp
            override suspend fun getSessionResults(
                grandPrix: GrandPrix,
                session: Session,
                openF1SessionKey: Long?,
                forceRefresh: Boolean
            ): List<SessionResultRow> {
                return listOf(
                    SessionResultRow(
                        position = 1,
                        driverNumber = 4,
                        code = "NOR",
                        driverName = "Lando Norris",
                        constructorId = "mclaren",
                        constructorName = "McLaren",
                        timeOrGap = "1:20.145",
                        bestLapTime = "1:20.145",
                        laps = 20
                    )
                )
            }
        }
        val fakeLiveRepo = FakeLiveTimingRepository(localRepo)
        val viewModel = LiveTimingViewModel(
            repository = localRepo,
            liveTimingRepository = fakeLiveRepo,
            coroutineScope = testScope
        )

        kotlinx.coroutines.delay(100)

        // Select FP1
        viewModel.selectCompletedSession("fp1")
        kotlinx.coroutines.delay(100)

        val stateBeforeRefresh = viewModel.uiState.value
        assertTrue(stateBeforeRefresh is LiveTimingUiState.InterSession)
        assertEquals("fp1", (stateBeforeRefresh as LiveTimingUiState.InterSession).selectedSessionId)

        // Refresh should preserve "fp1" instead of jumping to "fp2"
        viewModel.refresh()
        kotlinx.coroutines.delay(100)

        val stateAfterRefresh = viewModel.uiState.value
        assertTrue(stateAfterRefresh is LiveTimingUiState.InterSession)
        assertEquals("fp1", (stateAfterRefresh as LiveTimingUiState.InterSession).selectedSessionId)
    }

    @Test
    fun liveTimingViewModel_selectCompletedSession_switchesResults() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
        val pastSessionsGp = fakeGrandPrix.copy(
            sessions = listOf(
                Session("fp1", "Práctica Libre 1", "PL1", Instant.now().minus(java.time.Duration.ofHours(5))),
                Session("fp2", "Práctica Libre 2", "PL2", Instant.now().minus(java.time.Duration.ofHours(2))),
                Session("fp3", "Práctica Libre 3", "PL3", Instant.now().plus(java.time.Duration.ofHours(10)))
            )
        )
        val localRepo = object : F1Repository by fakeRepo {
            override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix = pastSessionsGp
            override suspend fun getSessionResults(
                grandPrix: GrandPrix,
                session: Session,
                openF1SessionKey: Long?,
                forceRefresh: Boolean
            ): List<SessionResultRow> {
                val bestTime = if (session.id == "fp1") "1:21.000" else "1:19.500"
                return listOf(
                    SessionResultRow(
                        position = 1,
                        driverNumber = 4,
                        code = "NOR",
                        driverName = "Lando Norris",
                        constructorId = "mclaren",
                        constructorName = "McLaren",
                        timeOrGap = bestTime,
                        bestLapTime = bestTime,
                        laps = 22
                    )
                )
            }
        }
        val fakeLiveRepo = FakeLiveTimingRepository(localRepo)
        val viewModel = LiveTimingViewModel(
            repository = localRepo,
            liveTimingRepository = fakeLiveRepo,
            coroutineScope = testScope
        )

        kotlinx.coroutines.delay(100)

        // Switch to FP1
        viewModel.selectCompletedSession("fp1")
        kotlinx.coroutines.delay(100)
        var state = viewModel.uiState.value as LiveTimingUiState.InterSession
        assertEquals("fp1", state.selectedSessionId)
        assertEquals("1:21.000", state.selectedSessionResults.first().bestLapTime)

        // Switch to FP2
        viewModel.selectCompletedSession("fp2")
        kotlinx.coroutines.delay(100)
        state = viewModel.uiState.value as LiveTimingUiState.InterSession
        assertEquals("fp2", state.selectedSessionId)
        assertEquals("1:19.500", state.selectedSessionResults.first().bestLapTime)

        // Switch back to FP1 (should hit cache instantly)
        viewModel.selectCompletedSession("fp1")
        state = viewModel.uiState.value as LiveTimingUiState.InterSession
        assertEquals("fp1", state.selectedSessionId)
        assertEquals("1:21.000", state.selectedSessionResults.first().bestLapTime)
    }

    @Test
    fun liveTimingViewModel_selectCompletedSession_withFallbackSession_doesNotCrash() = runBlocking {
        val testScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
        val pastSessionsGp = fakeGrandPrix.copy(
            sessions = listOf(
                Session("fp1", "Práctica Libre 1", "PL1", Instant.now().minus(java.time.Duration.ofHours(5))),
                Session("race", "Carrera", "CARR", Instant.now().plus(java.time.Duration.ofDays(1)))
            )
        )
        val localRepo = object : F1Repository by fakeRepo {
            override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix = pastSessionsGp
            override suspend fun getSessionResults(
                grandPrix: GrandPrix,
                session: Session,
                openF1SessionKey: Long?,
                forceRefresh: Boolean
            ): List<SessionResultRow> {
                return listOf(
                    SessionResultRow(
                        position = 1,
                        driverNumber = 63,
                        code = "RUS",
                        driverName = "George Russell",
                        constructorId = "mercedes",
                        constructorName = "Mercedes",
                        timeOrGap = "1:22.000",
                        bestLapTime = "1:22.000",
                        laps = 15
                    )
                )
            }
        }
        val fakeLiveRepo = FakeLiveTimingRepository(localRepo)
        val viewModel = LiveTimingViewModel(
            repository = localRepo,
            liveTimingRepository = fakeLiveRepo,
            coroutineScope = testScope
        )

        kotlinx.coroutines.delay(100)

        // Select session id not explicitly in completedSessions list
        viewModel.selectCompletedSession("fp2_extra")
        kotlinx.coroutines.delay(100)

        val state = viewModel.uiState.value
        assertTrue(state is LiveTimingUiState.InterSession)
        assertEquals("fp2_extra", (state as LiveTimingUiState.InterSession).selectedSessionId)
        assertEquals("RUS", state.selectedSessionResults.first().code)
    }
}

