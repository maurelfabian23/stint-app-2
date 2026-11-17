package com.stint.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stint.core.common.result.Result
import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.common.timer.CountdownEngine
import com.stint.core.network.repository.F1Repository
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

    private val _countdownState = MutableStateFlow(CountdownDisplayData(0, 0, 0, 0, isFinished = false))
    val countdownState: StateFlow<CountdownDisplayData> = _countdownState.asStateFlow()

    private var countdownJob: Job? = null
    private var loadJob: Job? = null

    init {
        loadDashboardData()
    }

    fun refresh() {
        loadDashboardData()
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
                        startCountdown(result.data.targetSessionTime)
                    }
                    is Result.Error -> {
                        // A failed refresh must not wipe out valid data that is already displayed.
                        if (_uiState.value !is HomeUiState.Success) {
                            _uiState.value = HomeUiState.Error(
                                result.exception.localizedMessage ?: "No se pudo cargar la información de la F1."
                            )
                        }
                    }
                }
            }
        }
    }

    private fun startCountdown(targetTime: java.time.Instant?) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            CountdownEngine.createCountdownFlow(targetTime).collectLatest { displayData ->
                _countdownState.value = displayData
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        loadJob?.cancel()
        countdownJob?.cancel()
    }
}
