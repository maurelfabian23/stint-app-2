package com.stint.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stint.core.common.result.Result
import com.stint.core.data.error.toDataError
import com.stint.core.data.repository.F1Repository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: F1Repository
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadDashboardData()
    }

    fun refresh() {
        // Show the "refreshing" indicator over the content that is already there.
        (_uiState.value as? HomeUiState.Success)?.let { _uiState.value = it.copy(isRefreshing = true, refreshError = null) }
        loadDashboardData()
    }

    /** The snackbar for a failed refresh was shown: don't show it again on recomposition. */
    fun onRefreshErrorShown() {
        (_uiState.value as? HomeUiState.Success)?.let { _uiState.value = it.copy(refreshError = null) }
    }

    private fun loadDashboardData() {
        // A refresh replaces the previous collector instead of stacking a new one on top of it.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            repository.getHomeDashboardStream().collectLatest { result ->
                when (result) {
                    is Result.Loading -> {
                        // Keep showing the content already on screen while refreshing; the full-screen
                        // spinner is only for the very first load.
                        if (_uiState.value !is HomeUiState.Success) {
                            _uiState.value = HomeUiState.Loading
                        }
                    }
                    is Result.Success -> {
                        _uiState.value = HomeUiState.Success(result.data)
                    }
                    is Result.Error -> {
                        val error = result.exception.toDataError()
                        val current = _uiState.value
                        _uiState.value = if (current is HomeUiState.Success) {
                            // A failed refresh must not wipe out valid data that is already displayed.
                            current.copy(isRefreshing = false, refreshError = error)
                        } else {
                            HomeUiState.Error(
                                result.exception.localizedMessage ?: "No se pudo cargar la información de la F1.",
                                error
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        loadJob?.cancel()
    }
}
