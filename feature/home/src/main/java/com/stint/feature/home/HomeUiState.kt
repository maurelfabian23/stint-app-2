package com.stint.feature.home

import com.stint.core.model.HomeDashboardData

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(val data: HomeDashboardData) : HomeUiState
    data class Error(val message: String) : HomeUiState
}
