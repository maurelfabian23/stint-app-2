package com.stint.feature.standings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stint.core.data.error.toDataError
import com.stint.core.data.repository.F1Repository
import androidx.lifecycle.SavedStateHandle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StandingsViewModel @Inject constructor(
    private val repository: F1Repository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val _uiState = MutableStateFlow<StandingsUiState>(StandingsUiState.Loading)
    val uiState: StateFlow<StandingsUiState> = _uiState.asStateFlow()

    // Survives process death: the user comes back to the drivers/constructors tab they were on.
    private var currentTab: StandingsTab
        get() = savedStateHandle.get<String>(KEY_TAB)?.let { name -> StandingsTab.entries.firstOrNull { it.name == name } }
            ?: StandingsTab.DRIVERS
        set(value) {
            savedStateHandle[KEY_TAB] = value.name
        }
    private var loadJob: Job? = null

    init {
        loadStandings()
    }

    fun selectTab(tab: StandingsTab) {
        currentTab = tab
        val current = _uiState.value
        if (current is StandingsUiState.Success) {
            _uiState.value = current.copy(selectedTab = tab)
        }
    }

    fun refresh() {
        loadStandings(isRefresh = true)
    }

    /** The snackbar for a failed refresh was shown: don't show it again on recomposition. */
    fun onRefreshErrorShown() {
        (_uiState.value as? StandingsUiState.Success)?.let { _uiState.value = it.copy(refreshError = null) }
    }

    private fun loadStandings(isRefresh: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val currentState = _uiState.value
            if (isRefresh && currentState is StandingsUiState.Success) {
                _uiState.value = currentState.copy(isRefreshing = true)
            } else if (!isRefresh) {
                _uiState.value = StandingsUiState.Loading
            }

            try {
                // coroutineScope, not a bare async: a failing async cancels its PARENT even if the failure is
                // caught at await(), which would send the exception to the uncaught-exception handler (a
                // crash on Android). Inside coroutineScope the failure is rethrown to this try/catch.
                val (drivers, constructors) = coroutineScope {
                    val driversDeferred = async { repository.getDriverStandings() }
                    val constructorsDeferred = async { repository.getConstructorStandings() }
                    driversDeferred.await() to constructorsDeferred.await()
                }

                _uiState.value = StandingsUiState.Success(
                    drivers = drivers,
                    constructors = constructors,
                    selectedTab = currentTab,
                    isRefreshing = false,
                    refreshError = null
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val latest = _uiState.value
                _uiState.value = if (latest is StandingsUiState.Success) {
                    // A failed refresh keeps the data already on screen (and reports the failure).
                    latest.copy(
                        isRefreshing = false,
                        refreshError = e.toDataError()
                    )
                } else {
                    StandingsUiState.Error(
                        e.localizedMessage ?: "No se pudieron cargar las clasificaciones de la F1.",
                        e.toDataError()
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        loadJob?.cancel()
    }

    private companion object {
        const val KEY_TAB = "selected_tab"
    }
}
