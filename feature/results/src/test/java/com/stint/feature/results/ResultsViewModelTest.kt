package com.stint.feature.results

import androidx.lifecycle.SavedStateHandle
import com.stint.core.model.DataError
import com.stint.core.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ResultsViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    @Test
    fun load_showsTheWeekends() = runTest {
        val vm = ResultsViewModel(FakeResultsRepository(weekends = { listOf(weekend(2), weekend(1)) }))

        val state = vm.uiState.value as ResultsUiState.Success
        assertEquals(listOf(2, 1), state.weekends.map { it.round })
    }

    @Test
    fun failedFirstLoad_isATypedError() = runTest {
        val vm = ResultsViewModel(FakeResultsRepository(weekends = { throw IOException("down") }))

        assertEquals(ResultsUiState.Error(DataError.Network), vm.uiState.value)
    }

    @Test
    fun failedRefresh_keepsTheListAndReportsTheError() = runTest {
        val repository = FakeResultsRepository(weekends = { listOf(weekend(1)) })
        val vm = ResultsViewModel(repository)

        repository.weekends = { throw IOException("down") }
        vm.refresh()

        val state = vm.uiState.value as ResultsUiState.Success
        assertEquals(listOf(1), state.weekends.map { it.round })
        assertEquals(DataError.Network, state.refreshError)

        vm.onRefreshErrorShown()
        assertNull((vm.uiState.value as ResultsUiState.Success).refreshError)
    }

    @Test
    fun openingAndClosingAWeekend() = runTest {
        val vm = ResultsViewModel(FakeResultsRepository(classification = { race(it) }))

        vm.openWeekend(22)
        assertEquals(22, vm.selectedRound.value)
        assertEquals(22, (vm.detailState.value as RaceDetailUiState.Content).race.round)

        vm.closeWeekend()
        assertNull(vm.selectedRound.value)
    }

    @Test
    fun weekendWithoutResults_saysSo_andAFailureCanBeRetried() = runTest {
        val repository = FakeResultsRepository()
        val vm = ResultsViewModel(repository)

        vm.openWeekend(23)
        assertEquals(RaceDetailUiState.NoResults, vm.detailState.value)

        repository.classification = { throw IOException("down") }
        vm.openWeekend(22)
        assertTrue(vm.detailState.value is RaceDetailUiState.Error)

        repository.classification = { race(it) }
        vm.retryDetail()
        assertTrue(vm.detailState.value is RaceDetailUiState.Content)
    }

    @Test
    fun sessions_areLoadedOnlyWhenSelected_andTheRaceIsTheDefault() = runTest {
        val repository = FakeResultsRepository(
            weekends = { listOf(weekend(22)) },
            sessionRows = { listOf(sessionRow()) }
        )
        val vm = ResultsViewModel(repository)

        vm.openWeekend(22)
        assertEquals("race", vm.selectedSessionId.value)
        assertTrue(repository.sessionRequests.isEmpty())

        vm.selectSession("fp1")
        assertEquals(listOf("fp1:11"), repository.sessionRequests)
        assertEquals(SessionResultsUiState.Content(listOf(sessionRow())), vm.sessionState.value)

        vm.openWeekend(22)
        assertEquals("race", vm.selectedSessionId.value)
    }

    @Test
    fun session_withoutTimes_isEmpty_butAnUnreachableOpenF1IsAnError() = runTest {
        val repository = FakeResultsRepository(weekends = { listOf(weekend(22)) })
        val vm = ResultsViewModel(repository)
        vm.openWeekend(22)

        vm.selectSession("fp1")
        assertEquals(SessionResultsUiState.Empty, vm.sessionState.value)

        repository.sessionKeys = { throw IOException("down") }
        vm.retryDetail()
        assertEquals(SessionResultsUiState.Error(DataError.Network), vm.sessionState.value)
    }

    @Test
    fun session_isStillShownWhenOnlyTheKeyLookupFails() = runTest {
        val repository = FakeResultsRepository(
            weekends = { listOf(weekend(22)) },
            sessionKeys = { throw IOException("down") },
            sessionRows = { listOf(sessionRow()) }
        )
        val vm = ResultsViewModel(repository)

        vm.openWeekend(22)
        vm.selectSession("fp1")

        assertTrue(vm.sessionState.value is SessionResultsUiState.Content)
    }

    @Test
    fun selectedSession_survivesProcessDeath() = runTest {
        val savedState = SavedStateHandle(mapOf("selected_round" to 22, "selected_session" to "fp1"))
        val repository = FakeResultsRepository(
            weekends = { listOf(weekend(22)) },
            sessionRows = { listOf(sessionRow()) }
        )

        val vm = ResultsViewModel(repository, savedState)

        assertEquals("fp1", vm.selectedSessionId.value)
        assertTrue(vm.sessionState.value is SessionResultsUiState.Content)
    }

    @Test
    fun raceFlow_isLoadedWhenItsTabIsOpened_once() = runTest {
        val repository = FakeResultsRepository(lapChart = { sampleChart() })
        val vm = ResultsViewModel(repository)

        vm.openWeekend(22)
        assertEquals(0, repository.lapChartRequests)

        vm.selectTab(DetailTab.RACE_FLOW)
        vm.selectTab(DetailTab.RESULTS)
        vm.selectTab(DetailTab.RACE_FLOW)

        assertEquals(1, repository.lapChartRequests)
        assertEquals(LapChartUiState.Content(sampleChart()), vm.lapChartState.value)

        vm.openWeekend(21)
        assertEquals(DetailTab.RESULTS, vm.selectedTab.value)
    }

    @Test
    fun raceFlow_withoutData_orFailing_canBeRetried() = runTest {
        val repository = FakeResultsRepository()
        val vm = ResultsViewModel(repository)
        vm.openWeekend(22)

        vm.selectTab(DetailTab.RACE_FLOW)
        assertEquals(LapChartUiState.Empty, vm.lapChartState.value)

        repository.lapChart = { throw IOException("down") }
        vm.retryDetail()
        assertEquals(LapChartUiState.Error(DataError.Network), vm.lapChartState.value)

        repository.lapChart = { sampleChart() }
        vm.retryDetail()
        assertTrue(vm.lapChartState.value is LapChartUiState.Content)
    }

    @Test
    fun openedWeekend_carriesItsCircuitOutline() = runTest {
        val repository = FakeResultsRepository(classification = { race(it) })
        repository.circuit = sampleCircuit()
        val vm = ResultsViewModel(repository)

        vm.openWeekend(22)

        assertEquals(sampleCircuit(), (vm.detailState.value as RaceDetailUiState.Content).circuit)
    }

    @Test
    fun seasons_goFromTheCurrentOneBackTo2023() = runTest {
        val vm = ResultsViewModel(FakeResultsRepository())

        assertEquals(listOf("2026", "2025", "2024", "2023"), vm.seasons.value)
        assertNull(vm.selectedSeason.value)
    }

    @Test
    fun anotherSeason_isUsedForItsListAndItsRaces() = runTest {
        val repository = FakeResultsRepository(weekends = { listOf(weekend(5)) }, classification = { race(it) })
        val vm = ResultsViewModel(repository)
        vm.openWeekend(22)

        vm.selectSeason("2024")
        assertNull("changing season closes the opened Grand Prix", vm.selectedRound.value)
        vm.openWeekend(5)

        assertEquals(listOf(null, "2024"), repository.listSeasons)
        assertEquals(listOf(null, "2024"), repository.classificationSeasons)

        vm.selectSeason("2026")
        assertNull("the current season is stored as none", vm.selectedSeason.value)
    }

    @Test
    fun aRoundAskedByAnotherScreen_isOfTheCurrentSeason() = runTest {
        val repository = FakeResultsRepository(classification = { race(it) })
        val vm = ResultsViewModel(repository)
        vm.selectSeason("2023")

        vm.openCurrentSeasonWeekend(22)

        assertNull(vm.selectedSeason.value)
        assertEquals(22, vm.selectedRound.value)
        assertEquals(listOf<String?>(null), repository.classificationSeasons)
    }

    @Test
    fun openedWeekend_survivesProcessDeath() = runTest {
        val savedState = SavedStateHandle(mapOf("selected_round" to 7))

        val vm = ResultsViewModel(FakeResultsRepository(classification = { race(it) }), savedState)

        assertEquals(7, vm.selectedRound.value)
        assertEquals(7, (vm.detailState.value as RaceDetailUiState.Content).race.round)
    }
}
