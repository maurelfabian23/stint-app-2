package com.stint.core.network.repository

import com.stint.core.model.CarTelemetry
import com.stint.core.model.GrandPrix
import com.stint.core.model.LiveSessionData
import com.stint.core.model.RealtimeConnectionState
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import com.stint.core.network.client.StintHttpClient
import com.stint.core.network.client.StintNetworkConfig
import com.stint.core.network.dto.RelayLiveSessionDto
import com.stint.core.network.dto.toDomain
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Robust implementation of LiveTimingRepository consuming the f1-livetiming-api relay protocol
 * with exponential backoff (1s -> 2s -> 4s -> 8s -> 15s), a 6-second heartbeat watchdog,
 * candidate endpoint fallback, and high-availability cached snapshots.
 */
class LiveTimingRepositoryImpl(
    private val client: HttpClient = StintHttpClient.client,
    private val fallbackRepository: F1Repository,
    /**
     * Optional production relay (WebSocket). `null` disables it. The previous default host
     * (f1-live-timing.onrender.com) answers 404 on every path, so it is no longer used.
     */
    private val relayWsUrl: String? = StintNetworkConfig.relayWsUrl,
    /** Optional production relay (REST snapshot). `null` disables it. */
    private val relayRestUrl: String? = StintNetworkConfig.relayRestUrl,
    /** Cleartext dev relays (emulator/localhost). Only honoured by debuggable builds. */
    private val localWsUrls: List<String> = if (StintNetworkConfig.allowLocalRelay) {
        listOf("ws://10.0.2.2:3000/api/live-stream", "ws://localhost:3000/api/live-stream")
    } else {
        emptyList()
    },
    private val localRestUrls: List<String> = if (StintNetworkConfig.allowLocalRelay) {
        listOf("http://10.0.2.2:3000/api/standings", "http://localhost:3000/api/standings")
    } else {
        emptyList()
    }
) : LiveTimingRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var streamingJob: Job? = null
    private var watchdogJob: Job? = null
    private val isRunning = AtomicBoolean(false)
    private var currentSessionKey: Long = 0L

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val _connectionState = MutableStateFlow(RealtimeConnectionState.DISCONNECTED)
    override val connectionState: Flow<RealtimeConnectionState> = _connectionState.asStateFlow()

    private val _liveSessionData = MutableStateFlow<LiveSessionData?>(null)
    override val liveSessionDataStream: Flow<LiveSessionData> = _liveSessionData.filterNotNull()

    @Volatile
    private var lastReceivedTimestamp: Long = 0L

    override suspend fun startRealtimeStreaming(sessionKey: Long) {
        val wasRunning = isRunning.getAndSet(true)
        if (wasRunning && currentSessionKey == sessionKey && streamingJob?.isActive == true) {
            return
        }

        if (currentSessionKey != sessionKey) _liveSessionData.value = null
        currentSessionKey = sessionKey

        // Provide immediate snapshot on startup so UI renders immediately
        scope.launch {
            try {
                if (_liveSessionData.value == null) {
                    val initialSnapshot = getLiveSessionSnapshot(sessionKey)
                    _liveSessionData.value = initialSnapshot
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Handled gracefully by fallback
            }
        }

        streamingJob?.cancel()
        streamingJob = scope.launch {
            var backoffDelayMs = 1000L
            val maxBackoffDelayMs = 15000L
            val wsCandidates = listOfNotNull(relayWsUrl) + localWsUrls

            if (wsCandidates.isEmpty()) {
                // No relay configured: there is nothing to reconnect to. The initial REST/OpenF1
                // snapshot (see above) is all this session gets; don't spin a pointless backoff loop.
                _connectionState.value = RealtimeConnectionState.DISCONNECTED
                return@launch
            }

            while (isActive && isRunning.get()) {
                _connectionState.value = if (backoffDelayMs > 1000L) {
                    RealtimeConnectionState.RECONNECTING
                } else {
                    RealtimeConnectionState.CONNECTING
                }

                var connectedSuccessfully = false

                for (endpoint in wsCandidates) {
                    if (!isActive || !isRunning.get()) break
                    try {
                        client.webSocket(urlString = endpoint) {
                            _connectionState.value = RealtimeConnectionState.CONNECTED
                            connectedSuccessfully = true
                            backoffDelayMs = 1000L // Reset backoff upon successful connection
                            lastReceivedTimestamp = System.currentTimeMillis()

                            startWatchdog(this)

                            for (frame in incoming) {
                                if (!isActive || !isRunning.get()) break
                                if (frame is Frame.Text) {
                                    val text = frame.readText()
                                    lastReceivedTimestamp = System.currentTimeMillis()
                                    try {
                                        val dto = json.decodeFromString<RelayLiveSessionDto>(text)
                                        val domainData = dto.toDomain()
                                        if (domainData.drivers.isNotEmpty() || domainData.sessionName.isNotBlank()) {
                                            _liveSessionData.value = domainData
                                        }
                                    } catch (e: Exception) {
                                        if (e is CancellationException) throw e
                                        // Ignore partial or unparseable heartbeat frames
                                    }
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        // Job was cancelled externally
                        break
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        // Connection failed or disconnected, try next candidate or enter backoff
                    } finally {
                        watchdogJob?.cancel()
                    }

                    if (connectedSuccessfully) {
                        break
                    }
                }

                if (!isRunning.get() || !isActive) break

                _connectionState.value = RealtimeConnectionState.RECONNECTING

                // If real-time stream has no data yet, fetch an initial REST snapshot
                // Do not repeatedly query remote OpenF1 REST on every reconnect tick
                if (_liveSessionData.value == null) {
                    try {
                        val fallbackSnapshot = fetchFastRestSnapshot(currentSessionKey)
                        _liveSessionData.value = fallbackSnapshot
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        // Retain existing state
                    }
                }

                delay(backoffDelayMs)
                backoffDelayMs = (backoffDelayMs * 2).coerceAtMost(maxBackoffDelayMs)
            }

            _connectionState.value = RealtimeConnectionState.DISCONNECTED
        }
    }

    override fun stopRealtimeStreaming() {
        isRunning.set(false)
        streamingJob?.cancel()
        watchdogJob?.cancel()
        streamingJob = null
        watchdogJob = null
        _connectionState.value = RealtimeConnectionState.DISCONNECTED
    }

    override suspend fun getLiveSessionSnapshot(sessionKey: Long): LiveSessionData {
        // Only reuse the cached snapshot if it belongs to the requested session (the repository is a singleton).
        _liveSessionData.value?.takeIf { sessionKey <= 0L || it.sessionKey == sessionKey }?.let { return it }

        return try {
            val fastSnapshot = fetchFastRestSnapshot(sessionKey)
            _liveSessionData.value = fastSnapshot
            fastSnapshot
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val fallbackData = fallbackRepository.getLiveSessionData(sessionKey)
            _liveSessionData.value = fallbackData
            fallbackData
        }
    }

    override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? {
        val currentTelemetry = _liveSessionData.value?.drivers
            ?.firstOrNull { it.driverNumber == driverNumber }
            ?.telemetry
        if (currentTelemetry != null) return currentTelemetry

        return fallbackRepository.getDriverTelemetry(sessionKey, driverNumber)
    }

    override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> {
        return fallbackRepository.getDriverRadios(sessionKey, driverNumber)
    }

    override suspend fun getSessionResults(
        grandPrix: GrandPrix,
        session: Session,
        openF1SessionKey: Long?,
        forceRefresh: Boolean
    ): List<SessionResultRow> {
        return fallbackRepository.getSessionResults(grandPrix, session, openF1SessionKey, forceRefresh)
    }

    override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> {
        return fallbackRepository.getSessionResults(sessionKey)
    }

    private suspend fun fetchFastRestSnapshot(sessionKey: Long): LiveSessionData {
        val restCandidates = listOfNotNull(relayRestUrl) + localRestUrls

        for (url in restCandidates) {
            try {
                val domain: LiveSessionData? = kotlinx.coroutines.withTimeoutOrNull<LiveSessionData>(1500L) {
                    val response = client.get(url).body<RelayLiveSessionDto>()
                    response.toDomain()
                }
                if (domain != null && (domain.drivers.isNotEmpty() || domain.sessionName.isNotBlank())) {
                    return domain
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Try next endpoint
            }
        }

        // If relay endpoints are unreachable, fall back to repository
        return fallbackRepository.getLiveSessionData(sessionKey)
    }

    /**
     * Heartbeat watchdog that monitors frame arrival times on the active WebSocket session.
     * If no frame arrives within 6 seconds, gracefully closes the active session to trigger
     * reconnection in the outer backoff loop without cancelling the streaming coroutine.
     */
    private fun startWatchdog(session: DefaultClientWebSocketSession) {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            while (isActive && isRunning.get()) {
                delay(2000L)
                val elapsed = System.currentTimeMillis() - lastReceivedTimestamp
                if (elapsed > 6000L && _connectionState.value == RealtimeConnectionState.CONNECTED) {
                    _connectionState.value = RealtimeConnectionState.RECONNECTING
                    try {
                        session.close(CloseReason(CloseReason.Codes.GOING_AWAY, "Watchdog heartbeat timeout"))
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        // Session already closed
                    }
                    break
                }
            }
        }
    }
}
