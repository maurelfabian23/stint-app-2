package com.stint.feature.livetiming

import com.stint.core.model.CarTelemetry
import com.stint.core.model.CircuitSpecs
import com.stint.core.model.DataError
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.GrandPrix
import com.stint.core.model.LiveSessionData
import com.stint.core.model.RaceResult
import com.stint.core.model.RealtimeConnectionState
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.SessionSchedule
import com.stint.core.model.TeamRadioClip

/**
 * UI State representation for the Live Timing screen across all Formula 1 weekend phases:
 * - UpcomingSession / Pre-Weekend: Countdown to first session, track specs, local schedule.
 * - LiveSession: Real-time telemetry, timing tower (P1-P20), race control, flags, weather.
 * - InterSession: Session results, completed sessions selector, next session countdown.
 * - PostWeekend: Grand Prix podium celebration, full race classification, fastest lap.
 * - Loading: Initial synchronization state.
 * - Error: Unrecoverable network or synchronization failure.
 */
sealed interface LiveTimingUiState {

    /** Initial loading or deep reconnection phase */
    data object Loading : LiveTimingUiState

    /**
     * Pre-Event / Upcoming Session phase with rich circuit layout specs,
     * local session schedule and countdown.
     */
    data class UpcomingSession(
        val grandPrix: GrandPrix,
        val nextSession: SessionSchedule,
        val sessionsSchedule: List<SessionSchedule>,
        /** `null` for circuits we have no reference data for (the UI then hides the specs). */
        val circuitSpecs: CircuitSpecs?
    ) : LiveTimingUiState

    /**
     * Active Live Session phase connected to the real-time relay stream.
     */
    data class LiveSession(
        val sessionData: LiveSessionData,
        val circuitName: String,
        val circuitId: String = "",
        val isLive: Boolean = true,
        val connectionState: RealtimeConnectionState = RealtimeConnectionState.CONNECTED,
        val selectedDriver: DriverLiveTiming? = null,
        val selectedDriverTelemetry: CarTelemetry? = null,
        val selectedDriverRadios: List<TeamRadioClip> = emptyList()
    ) : LiveTimingUiState

    /**
     * Inter-Session / Between-Sessions phase with consolidated results and countdown to next session.
     */
    data class InterSession(
        val grandPrix: GrandPrix,
        val nextSession: Session?,
        val completedSessions: List<Session>,
        val selectedSessionResults: List<SessionResultRow>,
        val selectedSessionId: String,
        val isLoadingResults: Boolean = false,
        /** Set when the results could not be fetched (as opposed to "no results yet"). */
        val resultsError: String? = null
    ) : LiveTimingUiState

    /**
     * Concluded Grand Prix weekend phase.
     */
    data class PostWeekend(
        val grandPrix: GrandPrix,
        val podium: List<RaceResult>,
        val fullResults: List<RaceResult>,
        val fastestLap: RaceResult?
    ) : LiveTimingUiState

    /**
     * Error state with retry action.
     */
    data class Error(
        val message: String,
        val canRetry: Boolean = true,
        /** Why it failed, when known: lets the UI say "needs a subscription" or "rate limited". */
        val error: DataError? = null
    ) : LiveTimingUiState
}

// Aliases matching domain state naming conventions
typealias UpcomingSessionState = LiveTimingUiState.UpcomingSession
typealias LiveSessionState = LiveTimingUiState.LiveSession
typealias InterSessionState = LiveTimingUiState.InterSession
typealias FinishedSessionState = LiveTimingUiState.InterSession
typealias PostWeekendState = LiveTimingUiState.PostWeekend
