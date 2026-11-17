package com.stint.feature.standings

import com.stint.core.model.ConstructorStanding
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
        /** Set when the last refresh failed but previous data is still shown (surfaced in phase 6). */
        val refreshError: String? = null
    ) : StandingsUiState
    data class Error(val message: String) : StandingsUiState
}
