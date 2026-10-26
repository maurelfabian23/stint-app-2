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
        assertTrue(state.pastRaces.isEmpty())
        assertEquals(false, state.isRefreshing)
    }

    @Test
    fun calendarUiState_successState_withPastRaces_holdsRacesByRound() {
        val month = YearMonth.of(2026, 3)
        val dummyPastRace = com.stint.core.model.PastRace(
            season = "2026",
            round = 1,
            raceName = "Australian GP",
            circuitId = "albert_park",
            circuitName = "Albert Park",
            country = "Australia",
            locality = "Melbourne",
            date = "2026-03-15",
            resultsCount = 1,
            results = listOf(
                com.stint.core.model.PastRaceResult(
                    position = 1,
                    positionText = "1",
                    points = 25f,
                    driverId = "russell",
                    permanentNumber = "63",
                    driverCode = "RUS",
                    givenName = "George",
                    familyName = "Russell",
                    fullName = "George Russell",
                    constructorId = "mercedes",
                    constructorName = "Mercedes",
                    grid = 1,
                    laps = 58,
                    status = "Finished"
                )
            )
        )

        val state = CalendarUiState.Success(
            season = "2026",
            allRaces = emptyList(),
            racesForSelectedMonth = emptyList(),
            availableMonths = listOf(month),
            selectedMonth = month,
            pastRaces = mapOf(1 to dummyPastRace),
            isRefreshing = false
        )

        assertEquals(1, state.pastRaces.size)
        assertEquals("Australian GP", state.pastRaces[1]?.raceName)
        assertEquals("George Russell", state.pastRaces[1]?.winner?.fullName)
    }

    @Test
    fun calendarUiState_errorState_holdsMessage() {
        val state = CalendarUiState.Error("Fallo de red")
        assertEquals("Fallo de red", state.message)
    }
}
