package com.stint.feature.results

import com.stint.core.model.DataError
import com.stint.core.model.PastRace
import com.stint.core.model.RaceWeekendSummary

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
    data class Content(val race: PastRace) : RaceDetailUiState
    /** The API answered and has no official results for this race. */
    data object NoResults : RaceDetailUiState
    data class Error(val error: DataError) : RaceDetailUiState
}
