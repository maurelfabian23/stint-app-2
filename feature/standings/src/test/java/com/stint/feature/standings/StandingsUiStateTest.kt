package com.stint.feature.standings

import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StandingsUiStateTest {

    @Test
    fun standingsTab_valuesAndTitles_areCorrect() {
        // Titles are string resources now (localized); the tabs must keep distinct labels.
        org.junit.Assert.assertNotEquals(StandingsTab.DRIVERS.titleRes, StandingsTab.CONSTRUCTORS.titleRes)
        assertEquals(2, StandingsTab.entries.size)
    }

    @Test
    fun standingsUiState_successState_canSwitchTabs() {
        val drivers = listOf(
            DriverStanding(
                position = 1,
                positionText = "1",
                points = 25f,
                wins = 1,
                driverId = "russell",
                permanentNumber = "63",
                code = "RUS",
                givenName = "George",
                familyName = "Russell",
                nationality = "British",
                constructorId = "mercedes",
                constructorName = "Mercedes",
                poles = 1
            )
        )
        val constructors = listOf(
            ConstructorStanding(
                position = 1,
                positionText = "1",
                points = 44f,
                wins = 1,
                constructorId = "mercedes",
                name = "Mercedes",
                nationality = "German",
                poles = 1
            )
        )

        val state = StandingsUiState.Success(
            drivers = drivers,
            constructors = constructors,
            selectedTab = StandingsTab.DRIVERS,
            isRefreshing = false
        )

        assertEquals(StandingsTab.DRIVERS, state.selectedTab)
        assertEquals(1, state.drivers.size)
        assertEquals(1, state.constructors.size)
        assertFalse(state.isRefreshing)

        val switchedState = state.copy(selectedTab = StandingsTab.CONSTRUCTORS, isRefreshing = true)
        assertEquals(StandingsTab.CONSTRUCTORS, switchedState.selectedTab)
        assertTrue(switchedState.isRefreshing)
    }

    @Test
    fun standingsUiState_errorState_containsMessage() {
        val errorState = StandingsUiState.Error("Fallo de red")
        assertEquals("Fallo de red", errorState.message)
    }

    @Test
    fun standingsUiState_loadingState_isSingleton() {
        assertEquals(StandingsUiState.Loading, StandingsUiState.Loading)
    }

    @Test
    fun standingsUiState_successState_defaultsToDriversTabAndNotRefreshing() {
        val state = StandingsUiState.Success(
            drivers = emptyList(),
            constructors = emptyList()
        )
        assertEquals(StandingsTab.DRIVERS, state.selectedTab)
        assertFalse(state.isRefreshing)
        assertTrue(state.drivers.isEmpty())
        assertTrue(state.constructors.isEmpty())
    }
}
