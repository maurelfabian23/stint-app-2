package com.stint.feature.home

import com.stint.core.model.DataError
import com.stint.core.model.HomeDashboardData

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(
        val data: HomeDashboardData,
        /** A refresh is in flight; the content stays on screen meanwhile. */
        val isRefreshing: Boolean = false,
        /** The last refresh failed but the previous data is still shown (surfaced as a snackbar). */
        val refreshError: DataError? = null
    ) : HomeUiState

    data class Error(val message: String, val error: DataError? = null) : HomeUiState
}
