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

    /** Round of the opened Grand Prix (`null` = the list). Survives process death. */
    val selectedRound: StateFlow<Int?> = savedStateHandle.getStateFlow<Int?>(KEY_SELECTED_ROUND, null)

    private val _detailState = MutableStateFlow<RaceDetailUiState>(RaceDetailUiState.Loading)
    val detailState: StateFlow<RaceDetailUiState> = _detailState.asStateFlow()

    private var listJob: Job? = null
    private var detailJob: Job? = null

    init {
        loadWeekends()
        selectedRound.value?.let(::loadClassification)
    }

    fun refresh() = loadWeekends(isRefresh = true)

    /** The snackbar for a failed refresh was shown: don't show it again on recomposition. */
    fun onRefreshErrorShown() {
        (_uiState.value as? ResultsUiState.Success)?.let { _uiState.value = it.copy(refreshError = null) }
    }

    fun openWeekend(round: Int) {
        savedStateHandle[KEY_SELECTED_ROUND] = round
        loadClassification(round)
    }

    fun closeWeekend() {
        detailJob?.cancel()
        savedStateHandle[KEY_SELECTED_ROUND] = null
    }

    fun retryClassification() {
        selectedRound.value?.let(::loadClassification)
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
                val weekends = repository.getCompletedWeekends(forceRefresh = isRefresh)
                _uiState.value = ResultsUiState.Success(weekends)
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

    private fun loadClassification(round: Int) {
        detailJob?.cancel()
        _detailState.value = RaceDetailUiState.Loading
        detailJob = viewModelScope.launch {
            _detailState.value = try {
                repository.getRaceClassification(round)
                    ?.let { RaceDetailUiState.Content(it) }
                    ?: RaceDetailUiState.NoResults
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                RaceDetailUiState.Error(e.toDataError())
            }
        }
    }

    private companion object {
        const val KEY_SELECTED_ROUND = "selected_round"
    }
}
