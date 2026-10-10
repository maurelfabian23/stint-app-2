package com.stint.feature.livetiming

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.common.time.TimeUtils
import com.stint.core.common.timer.CountdownEngine
import com.stint.core.model.CarTelemetry
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.GrandPrix
import com.stint.core.model.LiveSessionData
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.RaceResult
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import com.stint.core.network.dto.OpenF1SessionDto
import com.stint.core.network.repository.F1Repository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * ViewModel orchestrating the Live Timing state machine across all phases of an F1 Grand Prix:
 * - Pre-Weekend: Countdown to first practice session & track technical specs.
 * - Live Session: Real-time 2.5s polling of 22 drivers, GPS map coords, race control & telemetry sheet.
 * - Inter-Session: Transition between sessions, completed session leaderboards & countdown to next session.
 * - Post-Weekend: Concluded Grand Prix podium (P1, P2, P3), full classification, DNFs & fastest lap.
 */
class LiveTimingViewModel(
    private val repository: F1Repository = F1Repository.create()
) : ViewModel() {

    private val _uiState = MutableStateFlow<LiveTimingUiState>(LiveTimingUiState.Loading)
    val uiState: StateFlow<LiveTimingUiState> = _uiState.asStateFlow()

    private val _countdownState = MutableStateFlow(CountdownDisplayData(0, 0, 0, 0, isFinished = false))
    val countdownState: StateFlow<CountdownDisplayData> = _countdownState.asStateFlow()

    private var pollingJob: Job? = null
    private var countdownJob: Job? = null
    private var cachedGrandPrix: GrandPrix? = null
    private var activeSessionKey: Long = 0L
    private val sessionKeysBySessionId = mutableMapOf<String, Long>()

    init {
        loadLiveTimingData()
    }

    /**
     * Refreshes the current Grand Prix timing data and session phase.
     */
    fun refresh() {
        loadLiveTimingData(forceRefresh = true)
    }

    /**
     * Selects an individual driver from the timing tower or circuit map to inspect
     * real-time RPM, speed, throttle, brake, DRS and team radio communication.
     */
    fun selectDriver(driver: DriverLiveTiming?) {
        if (driver == null) {
            dismissDriverDetails()
            return
        }

        val currentState = _uiState.value
        if (currentState !is LiveTimingUiState.LiveSession) return

        _uiState.value = currentState.copy(
            selectedDriver = driver,
            selectedDriverTelemetry = driver.telemetry
        )

        viewModelScope.launch {
            try {
                val telemetry = repository.getDriverTelemetry(
                    sessionKey = currentState.sessionData.sessionKey,
                    driverNumber = driver.driverNumber
                )
                val radios = repository.getDriverRadios(
                    sessionKey = currentState.sessionData.sessionKey,
                    driverNumber = driver.driverNumber
                )

                val updatedState = _uiState.value
                if (updatedState is LiveTimingUiState.LiveSession &&
                    updatedState.selectedDriver?.driverNumber == driver.driverNumber
                ) {
                    _uiState.value = updatedState.copy(
                        selectedDriverTelemetry = telemetry ?: driver.telemetry,
                        selectedDriverRadios = radios
                    )
                }
            } catch (e: Exception) {
                // Silently retain fallback telemetry
            }
        }
    }

    /**
     * Dismisses the open driver telemetry bottom sheet.
     */
    fun dismissDriverDetails() {
        val currentState = _uiState.value
        if (currentState is LiveTimingUiState.LiveSession) {
            _uiState.value = currentState.copy(
                selectedDriver = null,
                selectedDriverTelemetry = null,
                selectedDriverRadios = emptyList()
            )
        }
    }

    /**
     * Switches the displayed completed session results during the inter-session weekend phase.
     */
    fun selectCompletedSession(sessionId: String) {
        val currentState = _uiState.value
        if (currentState !is LiveTimingUiState.InterSession) return
        if (currentState.selectedSessionId == sessionId) return

        _uiState.value = currentState.copy(
            selectedSessionId = sessionId,
            isLoadingResults = true
        )

        val targetSessionKey = sessionKeysBySessionId[sessionId] ?: activeSessionKey

        viewModelScope.launch {
            try {
                val results = repository.getSessionResults(targetSessionKey)
                val latestState = _uiState.value
                if (latestState is LiveTimingUiState.InterSession &&
                    latestState.selectedSessionId == sessionId
                ) {
                    _uiState.value = latestState.copy(
                        selectedSessionResults = results,
                        isLoadingResults = false
                    )
                }
            } catch (e: Exception) {
                val latestState = _uiState.value
                if (latestState is LiveTimingUiState.InterSession) {
                    _uiState.value = latestState.copy(isLoadingResults = false)
                }
            }
        }
    }

    private fun loadLiveTimingData(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = LiveTimingUiState.Loading

            try {
                // Fetch next Grand Prix and OpenF1 session
                val nextGp = repository.getNextGrandPrix(forceRefresh)
                    ?: repository.getSeasonCalendar(forceRefresh).firstOrNull()

                if (nextGp == null) {
                    _uiState.value = LiveTimingUiState.Error("No se pudo obtener la programación del Gran Premio.")
                    return@launch
                }

                cachedGrandPrix = nextGp

                val openF1Session = try {
                    repository.getLatestOpenF1Session()
                } catch (e: Exception) {
                    null
                }
                activeSessionKey = openF1Session?.session_key ?: 0L

                val openF1Sessions = try {
                    repository.getOpenF1Sessions(countryName = nextGp.country, year = 2026)
                        .ifEmpty { repository.getOpenF1Sessions(year = 2026) }
                } catch (e: Exception) {
                    emptyList()
                }

                // Determine weekend schedule and current phase
                val sessions = if (nextGp.sessions.isNotEmpty()) {
                    nextGp.sessions.sortedBy { it.startTime ?: Instant.MAX }
                } else {
                    generateDefaultWeekendSessions(nextGp)
                }

                sessionKeysBySessionId.clear()
                for (s in sessions) {
                    val key = resolveOpenF1SessionKey(s, openF1Sessions)
                    if (key != null) {
                        sessionKeysBySessionId[s.id] = key
                    }
                }

                val now = Instant.now()
                val firstSession = sessions.firstOrNull { it.startTime != null }
                val lastSession = sessions.lastOrNull { it.startTime != null }
                val lastSessionDuration = lastSession?.let { getSessionDuration(it) } ?: Duration.ofHours(2)

                // 1. Check for Active Live Session based on exact session type duration
                val activeSession = sessions.firstOrNull { session ->
                    val start = session.startTime ?: return@firstOrNull false
                    val duration = getSessionDuration(session)
                    val end = start.plus(duration)
                    now.isAfter(start) && now.isBefore(end)
                }

                val activeMappedKey = activeSession?.id?.let { sessionKeysBySessionId[it] }
                if (activeMappedKey != null && activeMappedKey > 0L) {
                    activeSessionKey = activeMappedKey
                }

                val isOpenF1Live = openF1Session != null && !openF1Session.is_cancelled && (
                    TimeUtils.parseIsoInstant(openF1Session.date_start)?.let { start ->
                        val end = TimeUtils.parseIsoInstant(openF1Session.date_end)
                        if (end != null) {
                            now.isAfter(start) && now.isBefore(end)
                        } else {
                            val duration = if (openF1Session.session_type?.contains("practice", ignoreCase = true) == true) {
                                Duration.ofMinutes(60)
                            } else Duration.ofMinutes(120)
                            now.isAfter(start) && now.isBefore(start.plus(duration))
                        }
                    } ?: false
                )

                if (activeSession != null || isOpenF1Live) {
                    countdownJob?.cancel()
                    val initialData = repository.getLiveSessionData(activeSessionKey)
                    val isSessionReallyLive = !initialData.isSessionFinished && initialData.raceStatus != LiveTimingStatus.CHEQUERED

                    _uiState.value = LiveTimingUiState.LiveSession(
                        sessionData = initialData,
                        circuitName = nextGp.circuitName,
                        circuitId = nextGp.circuitId,
                        isLive = isSessionReallyLive
                    )
                    if (isSessionReallyLive) {
                        startLivePolling(activeSessionKey, nextGp.circuitName, nextGp.circuitId)
                    } else {
                        pollingJob?.cancel()
                    }
                    return@launch
                }

                // Stop polling if we are not in an active live session
                pollingJob?.cancel()

                // 2. Check for Pre-Weekend Phase (now is before first session start)
                val firstSessionStart = firstSession?.startTime
                if (firstSession != null && firstSessionStart != null && now.isBefore(firstSessionStart)) {
                    startCountdown(firstSessionStart)
                    _uiState.value = LiveTimingUiState.PreWeekend(
                        grandPrix = nextGp,
                        nextSession = firstSession,
                        sessionsSchedule = sessions
                    )
                    return@launch
                }

                // 3. Check for Post-Weekend Phase (now is after Sunday race concluded)
                val lastSessionStart = lastSession?.startTime
                if (lastSession != null && lastSessionStart != null &&
                    now.isAfter(lastSessionStart.plus(lastSessionDuration))
                ) {
                    countdownJob?.cancel()
                    val lastRaceSummary = repository.getLastRaceSummary(forceRefresh)
                    val fullResults = lastRaceSummary?.second ?: emptyList()
                    val podium = fullResults.take(3)
                    val fastestLap = fullResults.firstOrNull { !it.fastestLapTime.isNullOrBlank() }

                    _uiState.value = LiveTimingUiState.PostWeekend(
                        grandPrix = nextGp,
                        podium = podium,
                        fullResults = fullResults,
                        fastestLap = fastestLap
                    )
                    return@launch
                }

                // 4. Default to Inter-Session Phase (during GP weekend between sessions)
                val completed = sessions.filter { session ->
                    val start = session.startTime ?: return@filter false
                    val duration = getSessionDuration(session)
                    now.isAfter(start.plus(duration))
                }
                val upcoming = sessions.firstOrNull { session ->
                    val start = session.startTime ?: return@firstOrNull false
                    now.isBefore(start)
                }

                val selectedSession = completed.lastOrNull() ?: sessions.first()
                val targetKey = sessionKeysBySessionId[selectedSession.id] ?: activeSessionKey
                val sessionResults = repository.getSessionResults(targetKey)

                startCountdown(upcoming?.startTime)
                _uiState.value = LiveTimingUiState.InterSession(
                    grandPrix = nextGp,
                    nextSession = upcoming,
                    completedSessions = completed.ifEmpty { listOf(sessions.first()) },
                    selectedSessionResults = sessionResults,
                    selectedSessionId = selectedSession.id
                )

            } catch (e: Exception) {
                _uiState.value = LiveTimingUiState.Error(
                    e.localizedMessage ?: "Error al sincronizar datos de Live Timing."
                )
            }
        }
    }

    private fun resolveOpenF1SessionKey(
        session: Session,
        openF1Sessions: List<OpenF1SessionDto>
    ): Long? {
        val sId = session.id.lowercase()
        val sName = session.name.lowercase()

        // 1. Try matching by start timestamp (within 3 hours)
        session.startTime?.let { startInstant ->
            val match = openF1Sessions.firstOrNull { dto ->
                dto.date_start?.let { TimeUtils.parseIsoInstant(it) }?.let { dtoStart ->
                    Duration.between(startInstant, dtoStart).abs().toMinutes() < 180
                } ?: false
            }
            if (match != null) return match.session_key
        }

        // 2. Try matching by session type / keywords
        return when {
            sId.contains("sprintqual") || sId.contains("shootout") || sName.contains("shootout") || (sName.contains("sprint") && sName.contains("qual")) -> {
                openF1Sessions.firstOrNull {
                    val n = it.session_name.lowercase()
                    n.contains("sprint") && (n.contains("qual") || n.contains("shootout"))
                }?.session_key
            }
            sId.contains("sprint") || sName.contains("sprint") -> {
                openF1Sessions.firstOrNull {
                    val n = it.session_name.lowercase()
                    n.contains("sprint") && !n.contains("qual") && !n.contains("shootout")
                }?.session_key
            }
            sId == "fp1" || sName.contains("libre 1") || sName.contains("practice 1") -> {
                openF1Sessions.firstOrNull {
                    val n = it.session_name.lowercase()
                    (n.contains("practice 1") || n.contains("fp1") || (n.contains("practice") && n.contains("1")))
                }?.session_key
            }
            sId == "fp2" || sName.contains("libre 2") || sName.contains("practice 2") -> {
                openF1Sessions.firstOrNull {
                    val n = it.session_name.lowercase()
                    (n.contains("practice 2") || n.contains("fp2") || (n.contains("practice") && n.contains("2")))
                }?.session_key
            }
            sId == "fp3" || sName.contains("libre 3") || sName.contains("practice 3") -> {
                openF1Sessions.firstOrNull {
                    val n = it.session_name.lowercase()
                    (n.contains("practice 3") || n.contains("fp3") || (n.contains("practice") && n.contains("3")))
                }?.session_key
            }
            sId.contains("qual") || sName.contains("clasific") -> {
                openF1Sessions.firstOrNull {
                    val n = it.session_name.lowercase()
                    (n.contains("qualifying") || n.contains("clasific")) && !n.contains("sprint")
                }?.session_key
            }
            sId.contains("race") || sName.contains("carrera") -> {
                openF1Sessions.firstOrNull {
                    val n = it.session_name.lowercase()
                    n.contains("race") && !n.contains("sprint")
                }?.session_key
            }
            else -> null
        }
    }

    private fun getSessionDuration(session: Session): Duration {
        val id = session.id.lowercase()
        val name = session.name.lowercase()
        return when {
            id.contains("fp") || name.contains("libre") || name.contains("practice") -> Duration.ofMinutes(60)
            id.contains("qual") || name.contains("clasific") || name.contains("shootout") -> Duration.ofMinutes(60)
            id.contains("sprint") && !id.contains("shootout") -> Duration.ofMinutes(45)
            id.contains("race") || name.contains("carrera") -> Duration.ofMinutes(120)
            else -> Duration.ofMinutes(60)
        }
    }

    private fun startLivePolling(sessionKey: Long, circuitName: String, circuitId: String) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                try {
                    val updatedData = repository.getLiveSessionData(sessionKey)
                    val currentState = _uiState.value
                    val isReallyLive = !updatedData.isSessionFinished && updatedData.raceStatus != LiveTimingStatus.CHEQUERED
                    if (currentState is LiveTimingUiState.LiveSession) {
                        val currentSelected = currentState.selectedDriver
                        val updatedSelectedDriver = if (currentSelected != null) {
                            updatedData.drivers.find { it.driverNumber == currentSelected.driverNumber }
                                ?: currentSelected
                        } else null

                        _uiState.value = currentState.copy(
                            sessionData = updatedData,
                            circuitName = circuitName,
                            circuitId = circuitId,
                            isLive = isReallyLive,
                            selectedDriver = updatedSelectedDriver
                        )
                    } else {
                        _uiState.value = LiveTimingUiState.LiveSession(
                            sessionData = updatedData,
                            circuitName = circuitName,
                            circuitId = circuitId,
                            isLive = isReallyLive
                        )
                    }
                    if (!isReallyLive) {
                        break
                    }
                } catch (e: Exception) {
                    // Retain current session state upon momentary network hiccups
                }
                delay(2500L) // Polling interval: 2.5s
            }
        }
    }

    private fun startCountdown(targetTime: Instant?) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            CountdownEngine.createCountdownFlow(targetTime).collectLatest { displayData ->
                _countdownState.value = displayData
            }
        }
    }

    private fun generateDefaultWeekendSessions(gp: GrandPrix): List<Session> {
        val raceInstant = gp.raceInstant ?: try {
            val date = LocalDate.parse(gp.raceDate)
            date.atTime(14, 0).toInstant(ZoneOffset.UTC)
        } catch (e: Exception) {
            Instant.now().plus(Duration.ofDays(3))
        }

        return listOf(
            Session("fp1", "Práctica Libre 1", "PL1", raceInstant.minus(Duration.ofHours(50))),
            Session("fp2", "Práctica Libre 2", "PL2", raceInstant.minus(Duration.ofHours(46))),
            Session("fp3", "Práctica Libre 3", "PL3", raceInstant.minus(Duration.ofHours(26))),
            Session("qualifying", "Clasificación", "CLAS", raceInstant.minus(Duration.ofHours(22))),
            Session("race", "Carrera", "CARR", raceInstant)
        )
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
        countdownJob?.cancel()
    }
}
