package com.stint.feature.results

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stint.core.designsystem.component.RefreshErrorSnackbar
import com.stint.core.designsystem.component.userMessage
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.model.RaceWeekendSummary
import com.stint.feature.results.component.RaceDetailContent
import com.stint.feature.results.component.RaceFlowContent
import com.stint.feature.results.component.SelectionChips
import com.stint.feature.results.component.SessionChips
import com.stint.feature.results.component.SessionResultsTable
import com.stint.feature.results.component.WeekendCard

/**
 * "Resultados" tab: the finished Grands Prix and, on top of the list, the one the user opened.
 *
 * @param isPageVisible whether the tab is on screen (a neighbour page of the pager is composed too
 * and must not swallow the back gesture).
 * @param requestedRound a round another screen asked to open; reported back through
 * [onRequestedRoundHandled].
 */
@Composable
fun ResultsRoute(
    modifier: Modifier = Modifier,
    isPageVisible: Boolean = true,
    requestedRound: Int? = null,
    onRequestedRoundHandled: () -> Unit = {},
    viewModel: ResultsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedRound by viewModel.selectedRound.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val selectedSessionId by viewModel.selectedSessionId.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val lapChartState by viewModel.lapChartState.collectAsStateWithLifecycle()
    val seasons by viewModel.seasons.collectAsStateWithLifecycle()
    val selectedSeason by viewModel.selectedSeason.collectAsStateWithLifecycle()

    LaunchedEffect(requestedRound) {
        if (requestedRound != null) {
            viewModel.openCurrentSeasonWeekend(requestedRound)
            onRequestedRoundHandled()
        }
    }
    BackHandler(enabled = isPageVisible && selectedRound != null) { viewModel.closeWeekend() }

    ResultsContent(
        uiState = uiState,
        selectedRound = selectedRound,
        detailState = detailState,
        selectedSessionId = selectedSessionId,
        sessionState = sessionState,
        onSelectSession = viewModel::selectSession,
        selectedTab = selectedTab,
        lapChartState = lapChartState,
        onSelectTab = viewModel::selectTab,
        seasons = seasons,
        selectedSeason = selectedSeason,
        onSelectSeason = viewModel::selectSeason,
        onOpenWeekend = viewModel::openWeekend,
        onCloseWeekend = viewModel::closeWeekend,
        onRefresh = viewModel::refresh,
        onRetryDetail = viewModel::retryDetail,
        onRefreshErrorShown = viewModel::onRefreshErrorShown,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsContent(
    uiState: ResultsUiState,
    selectedRound: Int?,
    detailState: RaceDetailUiState,
    onOpenWeekend: (Int) -> Unit,
    onCloseWeekend: () -> Unit,
    onRefresh: () -> Unit,
    onRetryDetail: () -> Unit,
    onRefreshErrorShown: () -> Unit,
    modifier: Modifier = Modifier,
    selectedSessionId: String = RACE_SESSION_ID,
    sessionState: SessionResultsUiState = SessionResultsUiState.Loading,
    onSelectSession: (String) -> Unit = {},
    selectedTab: DetailTab = DetailTab.RESULTS,
    lapChartState: LapChartUiState = LapChartUiState.Loading,
    onSelectTab: (DetailTab) -> Unit = {},
    seasons: List<String> = emptyList(),
    selectedSeason: String? = null,
    onSelectSeason: (String) -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    RefreshErrorSnackbar(
        error = (uiState as? ResultsUiState.Success)?.refreshError,
        snackbarHostState = snackbarHostState,
        onShown = onRefreshErrorShown
    )
    // Hoisted above the list/detail switch so coming back keeps the scroll position (per season).
    val listState = key(selectedSeason) { rememberLazyListState() }
    val selected = (uiState as? ResultsUiState.Success)?.weekends?.firstOrNull { it.round == selectedRound }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (selectedRound == null) {
                            stringResource(R.string.results_title)
                        } else {
                            selected?.grandPrix?.raceName
                                ?: (detailState as? RaceDetailUiState.Content)?.race?.raceName
                                ?: stringResource(R.string.results_round, selectedRound)
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (selectedRound != null) {
                        IconButton(onClick = onCloseWeekend) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.results_back)
                            )
                        }
                    }
                },
                actions = {
                    if (selectedRound == null) {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.results_refresh)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        if (selectedRound != null) {
            val sessions = selected?.grandPrix?.sessions.orEmpty()
            // Without the calendar (still loading) only the race can be shown.
            val session = sessions.firstOrNull { it.id == selectedSessionId && it.id != RACE_SESSION_ID }

            Column(modifier = contentModifier) {
                DetailTabs(selectedTab, onSelectTab)
                if (selectedTab == DetailTab.RACE_FLOW) {
                    val bodyModifier = Modifier.fillMaxSize()
                    when (lapChartState) {
                        LapChartUiState.Loading -> LoadingBox(bodyModifier)
                        is LapChartUiState.Content -> key(selectedRound) {
                            RaceFlowContent(lapChartState.chart, bodyModifier)
                        }
                        LapChartUiState.Empty -> MessageBox(
                            stringResource(R.string.results_no_lap_data),
                            bodyModifier,
                            onRetry = onRetryDetail
                        )
                        is LapChartUiState.Error ->
                            ErrorBox(lapChartState.error.userMessage(), onRetryDetail, bodyModifier)
                    }
                } else {
                    if (sessions.size > 1) {
                        key(selectedRound) {
                            SessionChips(sessions, session?.id ?: RACE_SESSION_ID, onSelectSession)
                        }
                    }
                    val bodyModifier = Modifier.fillMaxSize()
                    if (session == null) {
                        when (detailState) {
                            RaceDetailUiState.Loading -> LoadingBox(bodyModifier)
                            is RaceDetailUiState.Content ->
                                RaceDetailContent(detailState.race, bodyModifier, detailState.circuit)
                            RaceDetailUiState.NoResults ->
                                MessageBox(stringResource(R.string.results_no_classification), bodyModifier)
                            is RaceDetailUiState.Error ->
                                ErrorBox(detailState.error.userMessage(), onRetryDetail, bodyModifier)
                        }
                    } else {
                        when (sessionState) {
                            SessionResultsUiState.Loading -> LoadingBox(bodyModifier)
                            is SessionResultsUiState.Content ->
                                SessionResultsTable(session, sessionState.rows, bodyModifier)
                            SessionResultsUiState.Empty -> MessageBox(
                                stringResource(R.string.results_no_session_times),
                                bodyModifier,
                                onRetry = onRetryDetail
                            )
                            is SessionResultsUiState.Error ->
                                ErrorBox(sessionState.error.userMessage(), onRetryDetail, bodyModifier)
                        }
                    }
                }
            }
        } else {
            Column(modifier = contentModifier) {
                // Above the list, so another season can be chosen even if this one failed to load.
                if (seasons.size > 1) {
                    SelectionChips(seasons, selectedSeason ?: seasons.first(), { it }, onSelectSeason)
                }
                PullToRefreshBox(
                    isRefreshing = (uiState as? ResultsUiState.Success)?.isRefreshing == true,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (uiState) {
                        ResultsUiState.Loading -> LoadingBox(Modifier.fillMaxSize())
                        is ResultsUiState.Error ->
                            ErrorBox(uiState.error.userMessage(), onRefresh, Modifier.fillMaxSize())
                        is ResultsUiState.Success -> if (uiState.weekends.isEmpty()) {
                            MessageBox(stringResource(R.string.results_empty), Modifier.fillMaxSize())
                        } else {
                            WeekendList(uiState.weekends, listState, onOpenWeekend)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTabs(selected: DetailTab, onSelect: (DetailTab) -> Unit) {
    PrimaryTabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        DetailTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = {
                    Text(
                        stringResource(
                            if (tab == DetailTab.RESULTS) R.string.results_tab_results else R.string.results_tab_flow
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun WeekendList(
    weekends: List<RaceWeekendSummary>,
    listState: LazyListState,
    onOpenWeekend: (Int) -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(weekends, key = { it.round }) { weekend ->
            WeekendCard(
                weekend = weekend,
                onClick = { onOpenWeekend(weekend.round) },
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun LoadingBox(modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = F1Red)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.results_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MessageBox(message: String, modifier: Modifier, onRetry: (() -> Unit)? = null) {
    // Scrollable so that pull-to-refresh also works when there is nothing to list.
    LazyColumn(modifier = modifier) {
        item {
            Column(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (onRetry != null) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(onClick = onRetry) {
                        Text(stringResource(com.stint.core.designsystem.R.string.action_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier) {
    LazyColumn(modifier = modifier) {
        item {
            Column(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(24.dp),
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
                    text = stringResource(R.string.results_error_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onRetry) {
                    Text(stringResource(com.stint.core.designsystem.R.string.action_retry))
                }
            }
        }
    }
}
