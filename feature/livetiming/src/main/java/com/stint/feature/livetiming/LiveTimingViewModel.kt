package com.stint.feature.livetiming

import com.stint.core.model.DataError
import androidx.lifecycle.SavedStateHandle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stint.core.common.coroutines.suspendRunCatching
import com.stint.core.common.time.TimeUtils
import com.stint.core.common.timer.CountdownEngine
import com.stint.core.model.CarTelemetry
import com.stint.core.model.CircuitSpecs
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.GrandPrix
import com.stint.core.model.LiveSessionData
import com.stint.core.model.LiveSessionInfo
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.RaceResult
import com.stint.core.model.RealtimeConnectionState
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.SessionSchedule
import com.stint.core.model.SessionType
import com.stint.core.model.TeamRadioClip
import com.stint.core.data.error.toDataError
import com.stint.core.data.repository.F1Repository
import com.stint.core.data.repository.LiveTimingRepository
import com.stint.feature.livetiming.component.getCircuitTechnicalSpecs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/**
 * ViewModel orchestrating the Live Timing state machine across all phases of an F1 Grand Prix:
 * - UpcomingSession / Pre-Weekend: Countdown to opening session, track specifications, local session times.
 * - LiveSession: Real-time reactive telemetry streaming consuming the relay protocol (julesr0y/f1-livetiming-api)
 *   via WebSockets with exponential backoff and watchdog monitoring, retiring inefficient REST polling loops.
 * - Inter-Session: Transition between sessions, completed session leaderboards & countdown to next session.
 * - Post-Weekend: Concluded Grand Prix podium (P1, P2, P3), full classification, DNFs & fastest lap.
 */
@HiltViewModel
class LiveTimingViewModel(
    private val repository: F1Repository,
    private val liveTimingRepository: LiveTimingRepository,
    coroutineScope: CoroutineScope?,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    /** Hilt entry point. The primary constructor also takes a scope so tests can drive virtual time. */
    @Inject
    constructor(
        repository: F1Repository,
        liveTimingRepository: LiveTimingRepository,
        savedStateHandle: SavedStateHandle
    ) : this(repository, liveTimingRepository, null, savedStateHandle)

    private val effectiveScope: CoroutineScope = coroutineScope ?: viewModelScope

    private val _uiState = MutableStateFlow<LiveTimingUiState>(LiveTimingUiState.Loading)
    val uiState: StateFlow<LiveTimingUiState> = _uiState.asStateFlow()

    private var streamingJob: Job? = null
    private var connectionStateJob: Job? = null
    private var countdownJob: Job? = null
    private var loadJob: Job? = null

    // Streaming only runs while the app is in the foreground AND this page is the visible pager page.
    private var lifecycleStarted = true
    private var pageVisible = true
    private val canStream: Boolean get() = lifecycleStarted && pageVisible
    private var cachedGrandPrix: GrandPrix? = null
    private var activeSessionKey: Long = 0L
    private val sessionKeysBySessionId = mutableMapOf<String, Long>()
    private val sessionResultsCache = mutableMapOf<String, List<SessionResultRow>>()
    // Survives process death: the user comes back to the session they were looking at.
    private var currentSelectedSessionId: String?
        get() = savedStateHandle.get<String>(KEY_SELECTED_SESSION)
        set(value) {
            savedStateHandle[KEY_SELECTED_SESSION] = value
        }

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
     * Pauses live streaming (e.g. Android lifecycle onStop / background).
     */
    fun pauseStreaming() {
        liveTimingRepository.stopRealtimeStreaming()
    }

    /** Lifecycle alias for pauseStreaming */
    fun onLifecyclePause() {
        lifecycleStarted = false
        pauseStreaming()
    }

    /**
     * Called by the UI when this page becomes (in)visible in the pager. A page that is composed
     * off-screen (pre-composition of adjacent pages) must not keep a live socket open.
     */
    fun setPageVisible(visible: Boolean) {
        if (pageVisible == visible) return
        pageVisible = visible
        if (visible) {
            if (lifecycleStarted) resumeStreaming()
        } else {
            pauseStreaming()
        }
    }

    /**
     * Resumes live streaming (e.g. Android lifecycle onStart / foreground).
     */
    fun resumeStreaming() {
        val currentState = _uiState.value
        if (currentState is LiveTimingUiState.LiveSession && currentState.isLive) {
            effectiveScope.launch {
                liveTimingRepository.startRealtimeStreaming(activeSessionKey)
            }
        }
    }

    /** Lifecycle alias for resumeStreaming */
    fun onLifecycleResume() {
        lifecycleStarted = true
        if (canStream) resumeStreaming()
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

        effectiveScope.launch {
            // Independent requests: a telemetry failure must not hide the radios (and vice versa).
            val telemetry = suspendRunCatching {
                liveTimingRepository.getDriverTelemetry(
                    sessionKey = currentState.sessionData.sessionKey,
                    driverNumber = driver.driverNumber
                )
            }.getOrNull()
            val radios = suspendRunCatching {
                liveTimingRepository.getDriverRadios(
                    sessionKey = currentState.sessionData.sessionKey,
                    driverNumber = driver.driverNumber
                )
            }.getOrDefault(emptyList())

            val updatedState = _uiState.value
            if (updatedState is LiveTimingUiState.LiveSession &&
                updatedState.selectedDriver?.driverNumber == driver.driverNumber
            ) {
                _uiState.value = updatedState.copy(
                    selectedDriverTelemetry = telemetry ?: driver.telemetry,
                    selectedDriverRadios = radios
                )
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

        currentSelectedSessionId = sessionId
        val targetSession = currentState.completedSessions.find { it.id == sessionId }
            ?: cachedGrandPrix?.sessions?.find { it.id == sessionId }
            ?: Session(id = sessionId, name = sessionId, shortName = sessionId.uppercase(), startTime = null)

        val gp = currentState.grandPrix
        val cacheKey = "${gp.season}_${gp.round}_${sessionId}"

        if (sessionResultsCache.containsKey(cacheKey)) {
            val cachedResults = sessionResultsCache.getValue(cacheKey)
            _uiState.value = currentState.copy(
                selectedSessionId = sessionId,
                selectedSessionResults = cachedResults,
                isLoadingResults = false
            )
            return
        }

        _uiState.value = currentState.copy(
            selectedSessionId = sessionId,
            isLoadingResults = true
        )

        val targetSessionKey = sessionKeysBySessionId[sessionId] ?: activeSessionKey

        effectiveScope.launch {
            val outcome = suspendRunCatching {
                liveTimingRepository.getSessionResults(
                    grandPrix = gp,
                    session = targetSession,
                    openF1SessionKey = targetSessionKey,
                    forceRefresh = false
                )
            }
            // Only successful loads are cached: a failure (or a rate limit) must stay retryable.
            outcome.onSuccess { sessionResultsCache[cacheKey] = it }
            val latestState = _uiState.value
            if (latestState is LiveTimingUiState.InterSession && latestState.selectedSessionId == sessionId) {
                _uiState.value = latestState.copy(
                    selectedSessionResults = outcome.getOrDefault(emptyList()),
                    isLoadingResults = false,
                    resultsError = outcome.exceptionOrNull()?.toDataError()
                )
            }
        }
    }

    private fun loadLiveTimingData(forceRefresh: Boolean = false) {
        if (forceRefresh) {
            sessionResultsCache.clear()
        }
        val targetSessionId = currentSelectedSessionId ?: (uiState.value as? LiveTimingUiState.InterSession)?.selectedSessionId
        // Only one load may be in flight: a newer request supersedes (cancels) the previous one so
        // an older, slower response can never overwrite fresher state.
        loadJob?.cancel()
        loadJob = effectiveScope.launch {
            if (_uiState.value !is LiveTimingUiState.InterSession && _uiState.value !is LiveTimingUiState.LiveSession) {
                _uiState.value = LiveTimingUiState.Loading
            }

            try {
                // Fetch next Grand Prix
                val nextGp = repository.getNextGrandPrix(forceRefresh)
                    ?: repository.getSeasonCalendar(forceRefresh).firstOrNull()

                if (nextGp == null) {
                    _uiState.value = LiveTimingUiState.Error("No se pudo obtener la programación del Gran Premio.", error = DataError.NotFound)
                    return@launch
                }

                cachedGrandPrix = nextGp

                val openF1Session = try {
                    repository.getLatestSession()
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    null
                }
                activeSessionKey = openF1Session?.sessionKey ?: 0L

                // The year comes from the Grand Prix itself (null = no year filter), never a constant.
                val seasonYear = nextGp.season.toIntOrNull()
                val openF1Sessions = try {
                    repository.getSessions(countryName = nextGp.country, year = seasonYear)
                        .ifEmpty { repository.getSessions(year = seasonYear) }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    emptyList()
                }

                // Determine weekend schedule and current phase
                if (nextGp.sessions.isEmpty()) {
                    // The official schedule is not published yet: say so rather than inventing one.
                    _uiState.value = LiveTimingUiState.Error(
                        "Todavía no hay horario oficial de sesiones para ${nextGp.raceName}.",
                        error = DataError.NotFound
                    )
                    return@launch
                }
                val sessions = nextGp.sessions.sortedBy { it.startTime ?: Instant.MAX }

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

                // 1. Check for Active Live Session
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

                val isOpenF1Live = openF1Session != null && !openF1Session.isCancelled && (
                    TimeUtils.parseIsoInstant(openF1Session.dateStart)?.let { start ->
                        val end = TimeUtils.parseIsoInstant(openF1Session.dateEnd)
                        if (end != null) {
                            now.isAfter(start) && now.isBefore(end)
                        } else {
                            val duration = if (openF1Session.type?.contains("practice", ignoreCase = true) == true) {
                                Duration.ofMinutes(60)
                            } else Duration.ofMinutes(120)
                            now.isAfter(start) && now.isBefore(start.plus(duration))
                        }
                    } ?: false
                )

                if (activeSession != null || isOpenF1Live) {
                    val initialSnapshot = liveTimingRepository.getLiveSessionSnapshot(activeSessionKey)
                    val isSessionFinished = initialSnapshot.isSessionFinished ||
                        initialSnapshot.raceStatus == LiveTimingStatus.CHEQUERED

                    if (!isSessionFinished) {
                        startRealtimeLiveSession(
                            initialData = initialSnapshot,
                            circuitName = nextGp.circuitName,
                            circuitId = nextGp.circuitId,
                            sessionKey = activeSessionKey
                        )
                        return@launch
                    }
                }

                // Disconnect real-time streaming if not in live session
                stopRealtimeJobs()

                // 2. Check for Pre-Weekend Phase (now is before first session start)
                val firstSessionStart = firstSession?.startTime
                if (firstSession != null && firstSessionStart != null && now.isBefore(firstSessionStart)) {
                    startCountdown(firstSessionStart)
                    val circuitSpecs = getCircuitTechnicalSpecs(nextGp.circuitId)
                    val sessionSchedules = sessions.map { s ->
                        SessionSchedule(
                            id = s.id,
                            name = s.name,
                            shortName = s.shortName,
                            startTime = s.startTime,
                            localTimeFormatted = s.startTime?.let { TimeUtils.formatTime(it) } ?: "",
                            sessionType = getSessionType(s),
                            isCompleted = false,
                            isLiveNow = false
                        )
                    }
                    val firstSchedule = sessionSchedules.firstOrNull() ?: SessionSchedule(
                        id = firstSession.id,
                        name = firstSession.name,
                        shortName = firstSession.shortName,
                        startTime = firstSession.startTime,
                        localTimeFormatted = firstSession.startTime?.let { TimeUtils.formatTime(it) } ?: "",
                        sessionType = getSessionType(firstSession)
                    )

                    _uiState.value = LiveTimingUiState.UpcomingSession(
                        grandPrix = nextGp,
                        nextSession = firstSchedule,
                        sessionsSchedule = sessionSchedules,
                        circuitSpecs = circuitSpecs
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

                val selectedSession = completed.find { it.id == targetSessionId }
                    ?: completed.lastOrNull()
                    ?: sessions.first()
                currentSelectedSessionId = selectedSession.id
                val targetKey = sessionKeysBySessionId[selectedSession.id] ?: activeSessionKey

                val cacheKey = "${nextGp.season}_${nextGp.round}_${selectedSession.id}"
                var resultsError: DataError? = null
                val sessionResults = if (!forceRefresh && sessionResultsCache.containsKey(cacheKey)) {
                    sessionResultsCache.getValue(cacheKey)
                } else {
                    // A failure here must not take the whole screen down: show the sessions and an
                    // explicit "could not load results" message for this one.
                    val outcome = suspendRunCatching {
                        liveTimingRepository.getSessionResults(
                            grandPrix = nextGp,
                            session = selectedSession,
                            openF1SessionKey = targetKey,
                            forceRefresh = forceRefresh
                        )
                    }
                    outcome.onSuccess { sessionResultsCache[cacheKey] = it }
                    resultsError = outcome.exceptionOrNull()?.toDataError()
                    outcome.getOrDefault(emptyList())
                }

                startCountdown(upcoming?.startTime)
                _uiState.value = LiveTimingUiState.InterSession(
                    grandPrix = nextGp,
                    nextSession = upcoming,
                    completedSessions = completed.ifEmpty { listOf(sessions.first()) },
                    selectedSessionResults = sessionResults,
                    selectedSessionId = selectedSession.id,
                    resultsError = resultsError
                )

            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.value = LiveTimingUiState.Error(
                    message = e.localizedMessage ?: "Error al sincronizar datos de Live Timing.",
                    error = e.toDataError()
                )
            }
        }
    }

    private fun startRealtimeLiveSession(
        initialData: LiveSessionData,
        circuitName: String,
        circuitId: String,
        sessionKey: Long
    ) {
        countdownJob?.cancel()
        val isReallyLive = !initialData.isSessionFinished && initialData.raceStatus != LiveTimingStatus.CHEQUERED

        _uiState.value = LiveTimingUiState.LiveSession(
            sessionData = initialData,
            circuitName = circuitName,
            circuitId = circuitId,
            isLive = isReallyLive,
            connectionState = RealtimeConnectionState.CONNECTED
        )

        effectiveScope.launch {
            val circuit = repository.getCircuitOutline(circuitId)
            (_uiState.value as? LiveTimingUiState.LiveSession)
                ?.takeIf { it.circuitId == circuitId }
                ?.let { _uiState.value = it.copy(circuit = circuit) }
        }

        if (canStream) {
            effectiveScope.launch {
                liveTimingRepository.startRealtimeStreaming(sessionKey)
            }
        }

        connectionStateJob?.cancel()
        connectionStateJob = effectiveScope.launch {
            liveTimingRepository.connectionState.collect { connState ->
                val current = _uiState.value
                if (current is LiveTimingUiState.LiveSession) {
                    _uiState.value = current.copy(connectionState = connState)
                }
            }
        }

        streamingJob?.cancel()
        streamingJob = effectiveScope.launch {
            liveTimingRepository.liveSessionDataStream.collect { updatedData ->
                val current = _uiState.value
                if (current is LiveTimingUiState.LiveSession) {
                    val isSessionOngoing = !updatedData.isSessionFinished && updatedData.raceStatus != LiveTimingStatus.CHEQUERED

                    if (!isSessionOngoing && updatedData.raceStatus == LiveTimingStatus.CHEQUERED) {
                        handleChequeredFlagTransition(updatedData)
                        return@collect
                    }

                    val currentSelected = current.selectedDriver
                    val updatedSelectedDriver = if (currentSelected != null) {
                        updatedData.drivers.find { it.driverNumber == currentSelected.driverNumber }
                            ?: currentSelected
                    } else null

                    _uiState.value = current.copy(
                        sessionData = updatedData,
                        circuitName = circuitName,
                        circuitId = circuitId,
                        isLive = isSessionOngoing,
                        selectedDriver = updatedSelectedDriver,
                        selectedDriverTelemetry = updatedSelectedDriver?.telemetry ?: current.selectedDriverTelemetry
                    )
                }
            }
        }
    }

    private fun stopRealtimeJobs() {
        streamingJob?.cancel()
        connectionStateJob?.cancel()
        streamingJob = null
        connectionStateJob = null
        // Synchronous on purpose: this also runs from onCleared(), when effectiveScope is cancelled.
        liveTimingRepository.stopRealtimeStreaming()
    }

    private fun handleChequeredFlagTransition(finishedData: LiveSessionData) {
        val gp = cachedGrandPrix ?: return
        val isFinalRace = finishedData.sessionType == SessionType.RACE ||
            activeSessionKey == (sessionKeysBySessionId["race"] ?: -1L)

        effectiveScope.launch {
            stopRealtimeJobs()
            if (isFinalRace) {
                val lastRaceSummary = try { repository.getLastRaceSummary(forceRefresh = true) } catch (e: Exception) { if (e is CancellationException) throw e; null }
                val fullResults = lastRaceSummary?.second ?: emptyList()
                _uiState.value = LiveTimingUiState.PostWeekend(
                    grandPrix = gp,
                    podium = fullResults.take(3),
                    fullResults = fullResults,
                    fastestLap = fullResults.firstOrNull { !it.fastestLapTime.isNullOrBlank() }
                )
            } else {
                loadLiveTimingData(forceRefresh = true)
            }
        }
    }

    private fun getSessionType(session: Session): SessionType {
        val id = session.id.lowercase()
        val name = session.name.lowercase()
        return when {
            id.contains("race") || name.contains("carrera") -> SessionType.RACE
            id.contains("sprint") || name.contains("sprint") -> SessionType.SPRINT
            id.contains("qual") || name.contains("clasific") -> SessionType.QUALIFYING
            else -> SessionType.PRACTICE
        }
    }

    private fun resolveOpenF1SessionKey(
        session: Session,
        openF1Sessions: List<LiveSessionInfo>
    ): Long? {
        val sId = session.id.lowercase()
        val sName = session.name.lowercase()

        // 1. Match by timestamp
        session.startTime?.let { startInstant ->
            val match = openF1Sessions.firstOrNull { dto ->
                dto.dateStart?.let { TimeUtils.parseIsoInstant(it) }?.let { dtoStart ->
                    Duration.between(startInstant, dtoStart).abs().toMinutes() < 180
                } ?: false
            }
            if (match != null) return match.sessionKey
        }

        // 2. Match by session keyword
        return when {
            sId == "sq" || sId.contains("sprintqual") || sId.contains("shootout") || sName.contains("shootout") || (sName.contains("sprint") && (sName.contains("qual") || sName.contains("clasific"))) -> {
                openF1Sessions.firstOrNull {
                    val n = it.name.lowercase()
                    n.contains("sprint") && (n.contains("qual") || n.contains("shootout") || n.contains("clasific"))
                }?.sessionKey
            }
            sId.contains("sprint") || sName.contains("sprint") -> {
                openF1Sessions.firstOrNull {
                    val n = it.name.lowercase()
                    n.contains("sprint") && !n.contains("qual") && !n.contains("shootout")
                }?.sessionKey
            }
            sId == "fp1" || sName.contains("libre 1") || sName.contains("practice 1") -> {
                openF1Sessions.firstOrNull {
                    val n = it.name.lowercase()
                    (n.contains("practice 1") || n.contains("fp1") || (n.contains("practice") && n.contains("1")))
                }?.sessionKey
            }
            sId == "fp2" || sName.contains("libre 2") || sName.contains("practice 2") -> {
                openF1Sessions.firstOrNull {
                    val n = it.name.lowercase()
                    (n.contains("practice 2") || n.contains("fp2") || (n.contains("practice") && n.contains("2")))
                }?.sessionKey
            }
            sId == "fp3" || sName.contains("libre 3") || sName.contains("practice 3") -> {
                openF1Sessions.firstOrNull {
                    val n = it.name.lowercase()
                    (n.contains("practice 3") || n.contains("fp3") || (n.contains("practice") && n.contains("3")))
                }?.sessionKey
            }
            sId.contains("qual") || sName.contains("clasific") -> {
                openF1Sessions.firstOrNull {
                    val n = it.name.lowercase()
                    (n.contains("qualifying") || n.contains("clasific")) && !n.contains("sprint")
                }?.sessionKey
            }
            sId.contains("race") || sName.contains("carrera") -> {
                openF1Sessions.firstOrNull {
                    val n = it.name.lowercase()
                    n.contains("race") && !n.contains("sprint")
                }?.sessionKey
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

    /**
     * Schedules ONE reload for when [targetTime] is reached (e.g. the next session starts).
     *
     * A null or already-elapsed target means there is nothing to wait for: the engine would report
     * "finished" immediately and trigger a reload, which would start another countdown, and so on
     * (a tight reload loop). In that case no countdown is scheduled at all.
     */
    private fun startCountdown(targetTime: Instant?) {
        countdownJob?.cancel()
        countdownJob = null
        if (targetTime == null || !targetTime.isAfter(Instant.now())) return

        countdownJob = effectiveScope.launch {
            CountdownEngine.createCountdownFlow(targetTime).collectLatest { displayData ->
                if (displayData.isFinished) {
                    loadLiveTimingData()
                }
            }
        }
    }

    private companion object {
        const val KEY_SELECTED_SESSION = "selected_session"
    }

    override fun onCleared() {
        super.onCleared()
        stopRealtimeJobs()
        countdownJob?.cancel()
        loadJob?.cancel()
        // The repository is an app-wide singleton: it is NOT closed here, only its stream is stopped.
    }
}
