package com.stint.feature.home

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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class HomeViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val dashboard = HomeDashboardData(
        nextGp = null, activeOrNextSession = null, targetSessionTime = null,
        driverLeader = null, constructorLeader = null, lastRaceName = "Monza GP", lastRaceWinner = null
    )

    /** The dashboard stream is the only thing Home uses: the rest of the repository is not needed. */
    private class FakeRepo(val stream: Flow<Result<HomeDashboardData>>) : F1Repository {
        override fun getHomeDashboardStream() = stream
        override fun getDriverStandingsStream(): Flow<Result<List<DriverStanding>>> = emptyFlow()
        override fun getConstructorStandingsStream(): Flow<Result<List<ConstructorStanding>>> = emptyFlow()
        override suspend fun getDriverStandings(forceRefresh: Boolean): List<DriverStanding> = emptyList()
        override suspend fun getConstructorStandings(forceRefresh: Boolean): List<ConstructorStanding> = emptyList()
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

    @Test
    fun firstLoad_showsContent() = runTest {
        val stream = MutableSharedFlow<Result<HomeDashboardData>>()
        val vm = HomeViewModel(FakeRepo(stream))

        assertTrue(vm.uiState.value is HomeUiState.Loading)
        stream.emit(Result.Loading)
        stream.emit(Result.Success(dashboard))

        val state = vm.uiState.value as HomeUiState.Success
        assertEquals("Monza GP", state.data.lastRaceName)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun firstLoadFailure_isAnErrorWithItsCause() = runTest {
        val stream = MutableSharedFlow<Result<HomeDashboardData>>()
        val vm = HomeViewModel(FakeRepo(stream))

        stream.emit(Result.Error(IOException("no route to host")))

        val state = vm.uiState.value as HomeUiState.Error
        assertEquals(DataError.Network, state.error)
    }

    @Test
    fun refresh_keepsTheContentVisible_andShowsTheRefreshIndicator() = runTest {
        val stream = MutableSharedFlow<Result<HomeDashboardData>>()
        val vm = HomeViewModel(FakeRepo(stream))
        stream.emit(Result.Success(dashboard))

        vm.refresh()
        // the repository's stream starts with Loading on every refresh: it must not blank the screen
        stream.emit(Result.Loading)

        val refreshing = vm.uiState.value as HomeUiState.Success
        assertTrue(refreshing.isRefreshing)
        assertEquals("Monza GP", refreshing.data.lastRaceName)

        stream.emit(Result.Success(dashboard.copy(lastRaceName = "Spa GP")))
        val done = vm.uiState.value as HomeUiState.Success
        assertFalse(done.isRefreshing)
        assertEquals("Spa GP", done.data.lastRaceName)
    }

    @Test
    fun failedRefresh_keepsTheOldData_andReportsWhy() = runTest {
        val stream = MutableSharedFlow<Result<HomeDashboardData>>()
        val vm = HomeViewModel(FakeRepo(stream))
        stream.emit(Result.Success(dashboard))
        vm.refresh()

        stream.emit(Result.Error(IOException("offline")))

        val state = vm.uiState.value as HomeUiState.Success
        assertEquals("the old content is still there", "Monza GP", state.data.lastRaceName)
        assertFalse(state.isRefreshing)
        assertEquals(DataError.Network, state.refreshError)
    }

    @Test
    fun onRefreshErrorShown_clearsTheErrorSoTheSnackbarShowsOnce() = runTest {
        val stream = MutableSharedFlow<Result<HomeDashboardData>>()
        val vm = HomeViewModel(FakeRepo(stream))
        stream.emit(Result.Success(dashboard))
        vm.refresh()
        stream.emit(Result.Error(IOException("offline")))

        vm.onRefreshErrorShown()

        assertNull((vm.uiState.value as HomeUiState.Success).refreshError)
    }
}
