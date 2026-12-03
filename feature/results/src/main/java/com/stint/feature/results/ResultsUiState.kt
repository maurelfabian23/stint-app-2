package com.stint.feature.results

import com.stint.core.model.CircuitOutline
import com.stint.core.model.DataError
import com.stint.core.model.LapChart
import com.stint.core.model.PastRace
import com.stint.core.model.RaceWeekendSummary
import com.stint.core.model.SessionResultRow

/** The list of finished Grands Prix. */
sealed interface ResultsUiState {
    data object Loading : ResultsUiState

    data class Success(
        val weekends: List<RaceWeekendSummary>,
        val isRefreshing: Boolean = false,
        /** The last refresh failed but the previous data is still shown (shown as a snackbar). */
        val refreshError: DataError? = null
    ) : ResultsUiState

    data class Error(val error: DataError) : ResultsUiState
}

/** The classification of the opened Grand Prix. */
sealed interface RaceDetailUiState {
    data object Loading : RaceDetailUiState
    /** [circuit] is `null` when the app ships no outline for it. */
    data class Content(val race: PastRace, val circuit: CircuitOutline? = null) : RaceDetailUiState
    /** The API answered and has no official results for this race. */
    data object NoResults : RaceDetailUiState
    data class Error(val error: DataError) : RaceDetailUiState
}

/** Calendar id of the race session: the one shown when a Grand Prix is opened. */
internal const val RACE_SESSION_ID = "race"

/** The classification of any other session of the opened Grand Prix. */
sealed interface SessionResultsUiState {
    data object Loading : SessionResultsUiState
    data class Content(val rows: List<SessionResultRow>) : SessionResultsUiState
    /** No official times are available for this session. */
    data object Empty : SessionResultsUiState
    data class Error(val error: DataError) : SessionResultsUiState
}

/** Tabs of an opened Grand Prix. */
enum class DetailTab { RESULTS, RACE_FLOW }

/** The lap-by-lap chart of the opened Grand Prix. */
sealed interface LapChartUiState {
    data object Loading : LapChartUiState
    data class Content(val chart: LapChart) : LapChartUiState
    /** No lap-by-lap data has been published for this race. */
    data object Empty : LapChartUiState
    data class Error(val error: DataError) : LapChartUiState
}
