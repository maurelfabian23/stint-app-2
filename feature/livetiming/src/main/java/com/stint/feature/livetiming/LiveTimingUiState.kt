package com.stint.feature.livetiming

import com.stint.core.model.CarTelemetry
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.GrandPrix
import com.stint.core.model.LiveSessionData
import com.stint.core.model.RaceResult
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip

/**
 * UI State representation for the Live Timing screen across all Formula 1 weekend phases.
 */
sealed interface LiveTimingUiState {

    data object Loading : LiveTimingUiState

    data class PreWeekend(
        val grandPrix: GrandPrix,
        val nextSession: Session,
        val sessionsSchedule: List<Session>,
        val tyreCompounds: List<String> = listOf("C2 Duro", "C3 Medio", "C4 Blando")
    ) : LiveTimingUiState

    data class InterSession(
        val grandPrix: GrandPrix,
        val nextSession: Session?,
        val completedSessions: List<Session>,
        val selectedSessionResults: List<SessionResultRow>,
        val selectedSessionId: String,
        val isLoadingResults: Boolean = false
    ) : LiveTimingUiState

    data class LiveSession(
        val sessionData: LiveSessionData,
        val circuitName: String,
        val circuitId: String = "",
        val isLive: Boolean = true,
        val selectedDriver: DriverLiveTiming? = null,
        val selectedDriverTelemetry: CarTelemetry? = null,
        val selectedDriverRadios: List<TeamRadioClip> = emptyList()
    ) : LiveTimingUiState

    data class PostWeekend(
        val grandPrix: GrandPrix,
        val podium: List<RaceResult>,
        val fullResults: List<RaceResult>,
        val fastestLap: RaceResult?
    ) : LiveTimingUiState

    data class Error(val message: String) : LiveTimingUiState
}
