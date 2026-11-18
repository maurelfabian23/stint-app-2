package com.stint.feature.standings

import com.stint.core.common.result.Result
import com.stint.core.data.repository.F1Repository
import com.stint.core.model.CarTelemetry
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DataError
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.LiveSessionData
import com.stint.core.model.RaceResult
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import com.stint.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class StandingsViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private fun driver(id: String) = DriverStanding(
        position = 1, positionText = "1", points = 100f, wins = 3, driverId = id, permanentNumber = "1",
        code = id.take(3).uppercase(), givenName = "G", familyName = "F", nationality = "N",
        constructorId = "c", constructorName = "C"
    )

    private fun constructor(id: String) = ConstructorStanding(1, "1", 150f, 4, id, id, "N")

    /** Standings answer from a script: each call takes the next outcome (the last one repeats). */
    private class FakeRepo(
        private val drivers: MutableList<() -> List<DriverStanding>>,
        private val constructors: MutableList<() -> List<ConstructorStanding>>
    ) : F1Repository {
        override suspend fun getDriverStandings(forceRefresh: Boolean): List<DriverStanding> =
            (if (drivers.size > 1) drivers.removeAt(0) else drivers[0])()
        override suspend fun getConstructorStandings(forceRefresh: Boolean): List<ConstructorStanding> =
            (if (constructors.size > 1) constructors.removeAt(0) else constructors[0])()

        override fun getHomeDashboardStream(): Flow<Result<HomeDashboardData>> = emptyFlow()
        override fun getDriverStandingsStream(): Flow<Result<List<DriverStanding>>> = emptyFlow()
        override fun getConstructorStandingsStream(): Flow<Result<List<ConstructorStanding>>> = emptyFlow()
        override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix? = null
        override suspend fun getSeasonCalendar(forceRefresh: Boolean): List<GrandPrix> = emptyList()
        override fun getSeasonCalendarStream(): Flow<Result<List<GrandPrix>>> = emptyFlow()
        override suspend fun getDriverLeader(): DriverStanding? = null
        override suspend fun getConstructorLeader(): ConstructorStanding? = null
        override suspend fun getLastRaceSummary(forceRefresh: Boolean): Pair<String, List<RaceResult>>? = null
        override suspend fun getCurrentSeason(): String = "2026"
        override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData = error("unused")
        override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> = emptyList()
        override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? = null
        override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> = emptyList()
        override suspend fun getLatestSession() = null
    }

    private fun repo(vararg driverOutcomes: () -> List<DriverStanding>) =
        FakeRepo(driverOutcomes.toMutableList(), mutableListOf({ listOf(constructor("ferrari")) }))

    @Test
    fun load_showsBothTables() = runTest {
        val vm = StandingsViewModel(repo({ listOf(driver("max")) }))

        val state = vm.uiState.value as StandingsUiState.Success
        assertEquals(listOf("max"), state.drivers.map { it.driverId })
        assertEquals(1, state.constructors.size)
        assertNull(state.refreshError)
    }

    @Test
    fun firstLoadFailure_isAnErrorWithItsCause() = runTest {
        val vm = StandingsViewModel(repo({ throw IOException("no connection") }))

        val state = vm.uiState.value as StandingsUiState.Error
        assertEquals(DataError.Network, state.error)
    }

    @Test
    fun failedRefresh_keepsTheTables_andReportsWhy() = runTest {
        val vm = StandingsViewModel(repo({ listOf(driver("max")) }, { throw IOException("timeout") }))

        vm.refresh()

        val state = vm.uiState.value as StandingsUiState.Success
        assertEquals("the tables stay on screen", listOf("max"), state.drivers.map { it.driverId })
        assertFalse(state.isRefreshing)
        assertEquals(DataError.Network, state.refreshError)
    }

    @Test
    fun onRefreshErrorShown_clearsTheError() = runTest {
        val vm = StandingsViewModel(repo({ listOf(driver("max")) }, { throw IOException("timeout") }))
        vm.refresh()

        vm.onRefreshErrorShown()

        assertNull((vm.uiState.value as StandingsUiState.Success).refreshError)
    }

    @Test
    fun refreshThatSucceedsAfterAFailure_clearsTheError() = runTest {
        val vm = StandingsViewModel(
            repo({ listOf(driver("max")) }, { throw IOException("timeout") }, { listOf(driver("lando")) })
        )
        vm.refresh()
        assertTrue((vm.uiState.value as StandingsUiState.Success).refreshError != null)

        vm.refresh()

        val state = vm.uiState.value as StandingsUiState.Success
        assertEquals(listOf("lando"), state.drivers.map { it.driverId })
        assertNull(state.refreshError)
    }

    @Test
    fun selectedTab_isKeptAcrossARefresh() = runTest {
        val vm = StandingsViewModel(repo({ listOf(driver("max")) }))
        vm.selectTab(StandingsTab.CONSTRUCTORS)

        vm.refresh()

        assertEquals(StandingsTab.CONSTRUCTORS, (vm.uiState.value as StandingsUiState.Success).selectedTab)
    }

    @Test
    fun selectedTab_survivesProcessDeath_viaSavedStateHandle() = runTest {
        // The system recreates the ViewModel with the state it saved: same handle, new instance.
        val handle = androidx.lifecycle.SavedStateHandle()
        StandingsViewModel(repo({ listOf(driver("max")) }), handle).selectTab(StandingsTab.CONSTRUCTORS)

        val restored = StandingsViewModel(repo({ listOf(driver("max")) }), handle)

        assertEquals(StandingsTab.CONSTRUCTORS, (restored.uiState.value as StandingsUiState.Success).selectedTab)
    }
}
