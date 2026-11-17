package com.stint.core.network.repository

import com.stint.core.model.CarTelemetry
import com.stint.core.model.GrandPrix
import com.stint.core.model.LiveSessionData
import com.stint.core.model.RealtimeConnectionState
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for real-time Live Timing streaming backed by
 * the relay protocol (julesr0y/f1-livetiming-api) via WebSocket with
 * exponential backoff, health watchdog, and fast snapshot fallbacks.
 */
interface LiveTimingRepository {

    /**
     * Observable connection state (CONNECTING, CONNECTED, RECONNECTING, DISCONNECTED).
     */
    val connectionState: Flow<RealtimeConnectionState>

    /**
     * Flow emitting live session telemetry and timing updates at high frequency (1 Hz).
     */
    val liveSessionDataStream: Flow<LiveSessionData>

    /**
     * Initiates real-time streaming for the given session.
     */
    suspend fun startRealtimeStreaming(sessionKey: Long = 0L)

    /**
     * Pauses or cancels real-time streaming to conserve battery and bandwidth.
     *
     * Deliberately NOT `suspend`: it must be callable from `ViewModel.onCleared()`, where the
     * ViewModel's own coroutine scope is already cancelled.
     */
    fun stopRealtimeStreaming()

    /**
     * Stops streaming and releases every resource (coroutine scope, jobs) owned by this repository.
     * The instance must not be used afterwards.
     */
    fun close() {
        stopRealtimeStreaming()
    }

    /**
     * Fetches an immediate snapshot of the current session data.
     */
    suspend fun getLiveSessionSnapshot(sessionKey: Long = 0L): LiveSessionData

    /**
     * Retrieves specific car telemetry for a driver.
     */
    suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry?

    /**
     * Retrieves team radio communications for a driver.
     */
    suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip>

    /**
     * Retrieves consolidated classification results for a completed session with full GP & Session context.
     */
    suspend fun getSessionResults(
        grandPrix: GrandPrix,
        session: Session,
        openF1SessionKey: Long? = null,
        forceRefresh: Boolean = false
    ): List<SessionResultRow> = getSessionResults(openF1SessionKey ?: 0L)

    /**
     * Retrieves consolidated classification results for a completed session.
     */
    suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow>

    companion object {
        fun create(): LiveTimingRepository = LiveTimingRepositoryImpl()
    }
}
