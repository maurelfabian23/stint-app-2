package com.stint.feature.calendar

import com.stint.core.model.GrandPrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class CalendarUiStateTest {

    @Test
    fun calendarUiState_successState_holdsCorrectProperties() {
        val month = YearMonth.of(2026, 3)
        val state = CalendarUiState.Success(
            season = "2026",
            allRaces = emptyList(),
            racesForSelectedMonth = emptyList(),
            availableMonths = listOf(month),
            selectedMonth = month,
            isRefreshing = false
        )

        assertEquals("2026", state.season)
        assertEquals(month, state.selectedMonth)
        assertTrue(state.allRaces.isEmpty())
        assertEquals(false, state.isRefreshing)
    }

    @Test
    fun calendarUiState_errorState_holdsMessage() {
        val state = CalendarUiState.Error("Fallo de red")
        assertEquals("Fallo de red", state.message)
    }
}
