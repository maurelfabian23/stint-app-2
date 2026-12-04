package com.stint.feature.results

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stint.core.data.error.toDataError
import com.stint.core.data.repository.F1Repository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ResultsViewModel @Inject constructor(
    private val repository: F1Repository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val _uiState = MutableStateFlow<ResultsUiState>(ResultsUiState.Loading)
    val uiState: StateFlow<ResultsUiState> = _uiState.asStateFlow()

    /** Season chosen in the list; `null` = the current one. Survives process death. */
    val selectedSeason: StateFlow<String?> = savedStateHandle.getStateFlow<String?>(KEY_SELECTED_SEASON, null)

    private val _seasons = MutableStateFlow<List<String>>(emptyList())
    /** Seasons that can be browsed, the current one first. */
    val seasons: StateFlow<List<String>> = _seasons.asStateFlow()

    /** Round of the opened Grand Prix (`null` = the list). Survives process death. */
    val selectedRound: StateFlow<Int?> = savedStateHandle.getStateFlow<Int?>(KEY_SELECTED_ROUND, null)

    private val _detailState = MutableStateFlow<RaceDetailUiState>(RaceDetailUiState.Loading)
    val detailState: StateFlow<RaceDetailUiState> = _detailState.asStateFlow()

    /** Calendar id of the session being looked at (`fp1`, `qualy`, `race`...). */
    val selectedSessionId: StateFlow<String> = savedStateHandle.getStateFlow(KEY_SELECTED_SESSION, RACE_SESSION_ID)

    private val _sessionState = MutableStateFlow<SessionResultsUiState>(SessionResultsUiState.Loading)
    val sessionState: StateFlow<SessionResultsUiState> = _sessionState.asStateFlow()

    private val _selectedTab = MutableStateFlow(
        DetailTab.entries.firstOrNull { it.name == savedStateHandle.get<String>(KEY_SELECTED_TAB) } ?: DetailTab.RESULTS
    )
    val selectedTab: StateFlow<DetailTab> = _selectedTab.asStateFlow()

    private val _lapChartState = MutableStateFlow<LapChartUiState>(LapChartUiState.Loading)
    val lapChartState: StateFlow<LapChartUiState> = _lapChartState.asStateFlow()

    private var listJob: Job? = null
    private var lapChartJob: Job? = null
    private var detailJob: Job? = null
    private var sessionJob: Job? = null

    init {
        loadSeasons()
        loadWeekends()
        selectedRound.value?.let(::loadClassification)
        if (_selectedTab.value == DetailTab.RACE_FLOW) loadLapChart()
    }

    fun refresh() = loadWeekends(isRefresh = true)

    /** The snackbar for a failed refresh was shown: don't show it again on recomposition. */
    fun onRefreshErrorShown() {
        (_uiState.value as? ResultsUiState.Success)?.let { _uiState.value = it.copy(refreshError = null) }
    }

    fun selectSeason(season: String) {
        val chosen = season.takeIf { it != _seasons.value.firstOrNull() }
        if (chosen == selectedSeason.value) return
        closeWeekend()
        savedStateHandle[KEY_SELECTED_SEASON] = chosen
        _uiState.value = ResultsUiState.Loading
        loadWeekends()
    }

    /** Another screen asked for a round of the current season. */
    fun openCurrentSeasonWeekend(round: Int) {
        if (selectedSeason.value != null) {
            savedStateHandle[KEY_SELECTED_SEASON] = null
            _uiState.value = ResultsUiState.Loading
            loadWeekends()
        }
        openWeekend(round)
    }

    fun openWeekend(round: Int) {
        sessionJob?.cancel()
        lapChartJob?.cancel()
        setTab(DetailTab.RESULTS)
        _lapChartState.value = LapChartUiState.Loading
        savedStateHandle[KEY_SELECTED_SESSION] = RACE_SESSION_ID
        savedStateHandle[KEY_SELECTED_ROUND] = round
        loadClassification(round)
    }

    fun closeWeekend() {
        detailJob?.cancel()
        sessionJob?.cancel()
        lapChartJob?.cancel()
        savedStateHandle[KEY_SELECTED_ROUND] = null
    }

    /** The race flow costs a dozen requests: only downloaded when its tab is opened. */
    fun selectTab(tab: DetailTab) {
        if (tab == _selectedTab.value) return
        setTab(tab)
        if (tab == DetailTab.RACE_FLOW && _lapChartState.value !is LapChartUiState.Content) loadLapChart()
    }

    private fun setTab(tab: DetailTab) {
        savedStateHandle[KEY_SELECTED_TAB] = tab.name
        _selectedTab.value = tab
    }

    /** Sessions are only downloaded when the user looks at them. */
    fun selectSession(sessionId: String) {
        if (sessionId == selectedSessionId.value) return
        savedStateHandle[KEY_SELECTED_SESSION] = sessionId
        loadSession()
    }

    /** Retries whatever the opened Grand Prix is showing. */
    fun retryDetail() {
        if (_selectedTab.value == DetailTab.RACE_FLOW) {
            loadLapChart()
        } else if (selectedSessionId.value == RACE_SESSION_ID) {
            selectedRound.value?.let(::loadClassification)
        } else {
            loadSession()
        }
    }

    private fun loadWeekends(isRefresh: Boolean = false) {
        listJob?.cancel()
        listJob = viewModelScope.launch {
            val current = _uiState.value
            // Pulling to refresh an error screen is a retry: show the spinner again.
            _uiState.value = if (isRefresh && current is ResultsUiState.Success) {
                current.copy(isRefreshing = true)
            } else {
                ResultsUiState.Loading
            }

            try {
                val weekends = repository.getCompletedWeekends(selectedSeason.value, forceRefresh = isRefresh)
                _uiState.value = ResultsUiState.Success(weekends)
                // A session restored after process death needs the calendar before it can load.
                if (!isRefresh && selectedRound.value != null) loadSession()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val latest = _uiState.value
                _uiState.value = if (latest is ResultsUiState.Success) {
                    latest.copy(isRefreshing = false, refreshError = e.toDataError())
                } else {
                    ResultsUiState.Error(e.toDataError())
                }
            }
        }
    }

    private fun loadSeasons() {
        viewModelScope.launch {
            val current = try {
                repository.getCurrentSeason().toIntOrNull()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            } ?: return@launch
            _seasons.value = (current downTo FIRST_SEASON).map { it.toString() }
        }
    }

    private fun loadClassification(round: Int) {
        detailJob?.cancel()
        _detailState.value = RaceDetailUiState.Loading
        detailJob = viewModelScope.launch {
            _detailState.value = try {
                repository.getRaceClassification(round, selectedSeason.value)
                    ?.let { RaceDetailUiState.Content(it, repository.getCircuitOutline(it.circuitId)) }
                    ?: RaceDetailUiState.NoResults
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                RaceDetailUiState.Error(e.toDataError())
            }
        }
    }

    private fun loadLapChart() {
        val round = selectedRound.value ?: return
        lapChartJob?.cancel()
        _lapChartState.value = LapChartUiState.Loading
        lapChartJob = viewModelScope.launch {
            _lapChartState.value = try {
                repository.getLapChart(round, selectedSeason.value)
                    ?.let { LapChartUiState.Content(it) }
                    ?: LapChartUiState.Empty
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                LapChartUiState.Error(e.toDataError())
            }
        }
    }

    private fun loadSession() {
        sessionJob?.cancel()
        val sessionId = selectedSessionId.value
        if (sessionId == RACE_SESSION_ID) return
        _sessionState.value = SessionResultsUiState.Loading
        val grandPrix = (_uiState.value as? ResultsUiState.Success)?.weekends
            ?.firstOrNull { it.round == selectedRound.value }
            ?.grandPrix ?: return
        val session = grandPrix.sessions.firstOrNull { it.id == sessionId } ?: return

        sessionJob = viewModelScope.launch {
            _sessionState.value = try {
                // Without a key, cached rows (and Jolpica for qualifying and sprint) still work.
                var keyFailure: Exception? = null
                val key = try {
                    repository.getWeekendSessionKeys(grandPrix)[sessionId]
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    keyFailure = e
                    null
                }
                val rows = repository.getSessionResults(grandPrix, session, key)
                val failure = keyFailure
                when {
                    rows.isNotEmpty() -> SessionResultsUiState.Content(rows)
                    failure != null -> SessionResultsUiState.Error(failure.toDataError())
                    else -> SessionResultsUiState.Empty
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                SessionResultsUiState.Error(e.toDataError())
            }
        }
    }

    private companion object {
        /** OpenF1 (practice times, session keys, outlines) starts in 2023. */
        const val FIRST_SEASON = 2023
        const val KEY_SELECTED_SEASON = "selected_season"
        const val KEY_SELECTED_ROUND = "selected_round"
        const val KEY_SELECTED_SESSION = "selected_session"
        const val KEY_SELECTED_TAB = "selected_tab"
    }
}
