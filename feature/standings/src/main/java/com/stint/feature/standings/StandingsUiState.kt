package com.stint.feature.standings

import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DataError
import com.stint.core.model.DriverStanding

enum class StandingsTab(val title: String) {
    DRIVERS("Pilotos"),
    CONSTRUCTORS("Equipos")
}

sealed interface StandingsUiState {
    data object Loading : StandingsUiState
    data class Success(
        val drivers: List<DriverStanding>,
        val constructors: List<ConstructorStanding>,
        val selectedTab: StandingsTab = StandingsTab.DRIVERS,
        val isRefreshing: Boolean = false,
        /** Set when the last refresh failed but previous data is still shown (shown as a snackbar). */
        val refreshError: DataError? = null
    ) : StandingsUiState
    data class Error(val message: String, val error: DataError? = null) : StandingsUiState
}
