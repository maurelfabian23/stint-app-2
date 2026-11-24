package com.stint.feature.calendar

import com.stint.core.model.DataError
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stint.core.model.GrandPrix
import com.stint.core.model.PastRace
import com.stint.core.data.error.toDataError
import com.stint.core.data.repository.F1Repository
import com.stint.feature.calendar.util.CalendarDateUtils
import androidx.lifecycle.SavedStateHandle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import java.time.Duration
import java.time.Instant
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val repository: F1Repository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val _uiState = MutableStateFlow<CalendarUiState>(CalendarUiState.Loading)
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    // Survives process death: the user comes back to the month they were looking at.
    private var currentSelectedMonth: YearMonth?
        get() = savedStateHandle.get<String>(KEY_SELECTED_MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
        set(value) {
            savedStateHandle[KEY_SELECTED_MONTH] = value?.toString()
        }
    private var allSeasonRaces: List<GrandPrix> = emptyList()
    private var loadJob: Job? = null

    init {
        loadCalendar()
    }

    fun selectMonth(month: YearMonth) {
        currentSelectedMonth = month
        val current = _uiState.value
        if (current is CalendarUiState.Success) {
            val filtered = allSeasonRaces.filter {
                CalendarDateUtils.isGrandPrixInMonth(it, month)
            }
            _uiState.value = current.copy(
                selectedMonth = month,
                racesForSelectedMonth = filtered
            )
        }
    }

    fun refresh() {
        loadCalendar(isRefresh = true)
    }

    /** The snackbar for a failed refresh was shown: don't show it again on recomposition. */
    fun onRefreshErrorShown() {
        (_uiState.value as? CalendarUiState.Success)?.let { _uiState.value = it.copy(refreshError = null) }
    }

    private fun loadCalendar(isRefresh: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val current = _uiState.value
            if (isRefresh && current is CalendarUiState.Success) {
                _uiState.value = current.copy(isRefreshing = true)
            } else if (!isRefresh) {
                _uiState.value = CalendarUiState.Loading
            }

            try {
                supervisorScope {
                    val racesDeferred = async { repository.getSeasonCalendar(forceRefresh = isRefresh) }
                    val pastRacesDeferred = async { repository.getPastRaces(forceRefresh = isRefresh) }

                    val races = try { racesDeferred.await() } catch (e: Exception) { if (e is CancellationException) throw e; emptyList() }
                    val pastRacesList = try { pastRacesDeferred.await() } catch (e: Exception) { if (e is CancellationException) throw e; emptyList() }
                    val pastRacesMap = pastRacesList.associateBy { it.round }

                    allSeasonRaces = races

                    if (races.isEmpty()) {
                        _uiState.value = CalendarUiState.Error("No se encontraron Grandes Premios para esta temporada.", DataError.NotFound)
                        return@supervisorScope
                    }

                    val season = races.first().season
                    val availableMonths = races.flatMap { CalendarDateUtils.getGrandPrixYearMonths(it) }
                        .distinct()
                        .sorted()

                    val now = Instant.now()
                    val nextUpcomingGp = races.firstOrNull { gp ->
                        val raceEndTime = (gp.raceInstant ?: Instant.MIN).plus(Duration.ofHours(3))
                        now.isBefore(raceEndTime)
                    }

                    val defaultMonth = currentSelectedMonth
                        ?: (if (availableMonths.contains(YearMonth.now())) YearMonth.now() else null)
                        ?: (nextUpcomingGp?.let { gp ->
                            val gpMonths = CalendarDateUtils.getGrandPrixYearMonths(gp)
                            gpMonths.firstOrNull { it >= YearMonth.now() } ?: gpMonths.firstOrNull()
                        })
                        ?: availableMonths.firstOrNull()
                        ?: YearMonth.now()

                    val effectiveMonth = if (availableMonths.contains(defaultMonth)) {
                        defaultMonth
                    } else {
                        availableMonths.firstOrNull { it >= YearMonth.now() } ?: availableMonths.lastOrNull() ?: defaultMonth
                    }

                    currentSelectedMonth = effectiveMonth

                    val filteredRaces = races.filter {
                        CalendarDateUtils.isGrandPrixInMonth(it, effectiveMonth)
                    }

                    _uiState.value = CalendarUiState.Success(
                        season = season,
                        allRaces = races,
                        racesForSelectedMonth = filteredRaces,
                        availableMonths = availableMonths,
                        selectedMonth = effectiveMonth,
                        pastRaces = pastRacesMap,
                        isRefreshing = false,
                        refreshError = null
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val latest = _uiState.value
                _uiState.value = if (latest is CalendarUiState.Success) {
                    // A failed refresh keeps the calendar already on screen (and reports the failure).
                    latest.copy(isRefreshing = false, refreshError = e.toDataError())
                } else {
                    CalendarUiState.Error(
                        e.localizedMessage ?: "No se pudo cargar el calendario de la temporada.",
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
        const val KEY_SELECTED_MONTH = "selected_month"
    }
}
