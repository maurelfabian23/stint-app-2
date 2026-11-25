package com.stint.feature.calendar

import com.stint.feature.calendar.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.stint.core.designsystem.component.userMessage
import com.stint.core.designsystem.component.RefreshErrorSnackbar
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import android.annotation.SuppressLint
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.model.GrandPrix
import com.stint.core.model.PastRace
import com.stint.feature.calendar.component.GrandPrixWeekendCard
import com.stint.feature.calendar.component.MonthCalendarGrid
import com.stint.feature.calendar.component.MonthSelectorBar
import com.stint.feature.calendar.component.PastRaceResultsBottomSheet
import com.stint.feature.calendar.component.SessionDetailBottomSheet
import com.stint.feature.calendar.util.CalendarDateUtils
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CalendarContent(
        uiState = uiState,
        onMonthSelected = viewModel::selectMonth,
        onRefresh = viewModel::refresh,
        onRefreshErrorShown = viewModel::onRefreshErrorShown,
        modifier = modifier
    )
}

// The crossfade is keyed by the state *kind* on purpose and the content reads the latest state
// itself: keying by value would replay a full-screen crossfade on every live update.
@SuppressLint("UnusedCrossfadeTargetStateParameter")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarContent(
    uiState: CalendarUiState,
    onMonthSelected: (YearMonth) -> Unit,
    onRefresh: () -> Unit,
    onRefreshErrorShown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    RefreshErrorSnackbar(
        error = (uiState as? CalendarUiState.Success)?.refreshError,
        snackbarHostState = snackbarHostState,
        onShown = onRefreshErrorShown
    )

    // Open sheets survive rotation and process death: only the ids are saved (round + epoch day),
    // the GP / race itself is looked up again in the current state.
    var selectedGpRound by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedGpEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedPastRaceRound by rememberSaveable { mutableStateOf<Int?>(null) }
    fun openGp(gp: GrandPrix, date: LocalDate?) {
        selectedGpRound = gp.round
        selectedGpEpochDay = date?.toEpochDay()
    }
    fun closeGp() {
        selectedGpRound = null
        selectedGpEpochDay = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.calendar_title),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "F1",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = F1Red
                            )
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.calendar_refresh),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) { innerPadding ->
        // Key the crossfade by the *kind* of state (Loading/Success/Error...), not by the whole object:
        // keying by value would replay a full-screen crossfade on every live update / month change.
        PullToRefreshBox(
            isRefreshing = (uiState as? CalendarUiState.Success)?.isRefreshing == true,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(
                targetState = uiState::class,
                label = "CalendarContentCrossfade",
                modifier = Modifier.fillMaxSize()
            ) { _ ->
                val state = uiState
                when (state) {
                    CalendarUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = F1Red)
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = stringResource(R.string.calendar_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is CalendarUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = stringResource(R.string.calendar_error_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.error?.userMessage() ?: state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Button(onClick = onRefresh) {
                                    Text(stringResource(com.stint.core.designsystem.R.string.action_retry))
                                }
                            }
                        }
                    }

                    is CalendarUiState.Success -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Month Selector Bar (Horizontal chips)
                            MonthSelectorBar(
                                availableMonths = state.availableMonths,
                                selectedMonth = state.selectedMonth,
                                allRaces = state.allRaces,
                                onMonthSelected = onMonthSelected
                            )

                            // Main Scrollable Content: Calendar Grid + Grand Prix Cards
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Monthly Grid View
                                item(key = "calendar_grid_${state.selectedMonth}") {
                                    MonthCalendarGrid(
                                        selectedMonth = state.selectedMonth,
                                        monthRaces = state.racesForSelectedMonth,
                                        onDayClicked = { gp, date ->
                                            openGp(gp, date)
                                        }
                                    )
                                }

                                // Header for GP cards in this month
                                item(key = "section_header_${state.selectedMonth}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp, bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.calendar_gp_weekends),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.sp,
                                                fontSize = 12.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Text(
                                            text = pluralStringResource(R.plurals.calendar_races_count, state.racesForSelectedMonth.size, state.racesForSelectedMonth.size),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                }

                                if (state.racesForSelectedMonth.isEmpty()) {
                                    item(key = "empty_month_${state.selectedMonth}") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 32.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(
                                                    imageVector = Icons.Default.Info,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(36.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = stringResource(R.string.calendar_empty_month, CalendarDateUtils.getMonthName(state.selectedMonth)),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(
                                        items = state.racesForSelectedMonth,
                                        key = { it.round + it.raceName }
                                    ) { gp ->
                                        val pastRace = state.pastRaces[gp.round.toIntOrNull()]
                                        GrandPrixWeekendCard(
                                            grandPrix = gp,
                                            onDayClicked = { clickedGp, date ->
                                                openGp(clickedGp, date)
                                            },
                                            pastRace = pastRace,
                                            onViewResults = { race ->
                                                selectedPastRaceRound = race.round
                                            },
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }

                                item {
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }
                        }

                        // Modal Bottom Sheet when a day/GP is selected
                        state.allRaces.firstOrNull { it.round == selectedGpRound }?.let { gp ->
                            val date = selectedGpEpochDay?.let(LocalDate::ofEpochDay)
                            key(gp.round) {
                                val pastRace = state.pastRaces[gp.round.toIntOrNull()]
                                SessionDetailBottomSheet(
                                    grandPrix = gp,
                                    initialDate = date,
                                    pastRace = pastRace,
                                    onViewResults = { race ->
                                        closeGp()
                                        selectedPastRaceRound = race.round
                                    },
                                    onDismissRequest = { closeGp() }
                                )
                            }
                        }

                        // Modal Bottom Sheet when past race results are selected
                        selectedPastRaceRound?.let { state.pastRaces[it] }?.let { pastRace ->
                            key(pastRace.round) {
                                PastRaceResultsBottomSheet(
                                    pastRace = pastRace,
                                    onDismissRequest = {
                                        selectedPastRaceRound = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
