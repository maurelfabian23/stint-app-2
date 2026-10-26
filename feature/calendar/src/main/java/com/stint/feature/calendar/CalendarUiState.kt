package com.stint.feature.calendar

import com.stint.core.model.GrandPrix
import com.stint.core.model.PastRace
import java.time.YearMonth

sealed interface CalendarUiState {
    data object Loading : CalendarUiState

    data class Success(
        val season: String,
        val allRaces: List<GrandPrix>,
        val racesForSelectedMonth: List<GrandPrix>,
        val availableMonths: List<YearMonth>,
        val selectedMonth: YearMonth,
        val pastRaces: Map<Int, PastRace> = emptyMap(),
        val isRefreshing: Boolean = false
    ) : CalendarUiState

    data class Error(val message: String) : CalendarUiState
}
