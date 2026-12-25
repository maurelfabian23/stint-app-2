package com.stint.feature.home

import com.stint.feature.home.R
import androidx.compose.ui.res.stringResource
import com.stint.core.designsystem.component.userMessage
import com.stint.core.designsystem.component.RefreshErrorSnackbar
import androidx.compose.runtime.remember
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.stint.core.designsystem.theme.F1Red
import com.stint.feature.home.component.ConstructorLeaderCard
import com.stint.feature.home.component.DriverLeaderCard
import com.stint.feature.home.component.LastRacePodiumCard
import com.stint.feature.home.component.LastRaceWinnerCard
import com.stint.feature.home.component.NextGpHeroCard

@Composable
fun HomeRoute(
    onOpenLive: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenStandings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeScreen(
        uiState = uiState,
        onRefresh = viewModel::refresh,
        onRefreshErrorShown = viewModel::onRefreshErrorShown,
        onOpenLive = onOpenLive,
        onOpenCalendar = onOpenCalendar,
        onOpenResults = onOpenResults,
        onOpenStandings = onOpenStandings,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRefresh: () -> Unit,
    onRefreshErrorShown: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenStandings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    RefreshErrorSnackbar(
        error = (uiState as? HomeUiState.Success)?.refreshError,
        snackbarHostState = snackbarHostState,
        onShown = onRefreshErrorShown
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "STINT",
                            style = MaterialTheme.typography.titleLarge.copy(
                                // unslop-anything-ignore heavy-weight — brand wordmark
                                fontWeight = FontWeight.Black,
                                // unslop-anything-ignore tracked-caps-label — brand wordmark
                                letterSpacing = 2.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = ".",
                            style = MaterialTheme.typography.titleLarge.copy(
                                // unslop-anything-ignore heavy-weight — brand wordmark
                                fontWeight = FontWeight.Black,
                                fontSize = 26.sp
                            ),
                            color = F1Red
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "F1 Hub",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(com.stint.core.designsystem.R.string.action_refresh),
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
        PullToRefreshBox(
            isRefreshing = (uiState as? HomeUiState.Success)?.isRefreshing == true,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState) {
                is HomeUiState.Loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = F1Red,
                            strokeWidth = 3.dp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.home_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is HomeUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = uiState.error?.userMessage() ?: uiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onRefresh,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(com.stint.core.designsystem.R.string.action_retry))
                        }
                    }
                }
                is HomeUiState.Success -> {
                    val data = uiState.data
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 1. Tarjeta Principal Horizontal: Próximo GP + Cuenta Regresiva
                        item {
                            NextGpHeroCard(
                                grandPrix = data.nextGp,
                                activeOrNextSession = data.activeOrNextSession,
                                targetTime = data.targetSessionTime,
                                isGpLive = data.isGpLive,
                                // During the weekend the hero card opens Live Timing, otherwise the calendar.
                                onClick = if (data.isGpLive) onOpenLive else onOpenCalendar
                            )
                        }

                        // Sección Encabezado
                        item {
                            Text(
                                text = stringResource(R.string.home_championship_overview),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        // 2. Grid de 2 por fila (Row 1): Líder Pilotos & Líder Constructores
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    DriverLeaderCard(leader = data.driverLeader, onClick = onOpenStandings)
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    ConstructorLeaderCard(leader = data.constructorLeader, onClick = onOpenStandings)
                                }
                            }
                        }

                        // 3. Grid de 2 por fila (Row 2): Ganador Último GP & Podio Último GP
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    LastRaceWinnerCard(
                                        raceName = data.lastRaceName,
                                        winner = data.lastRaceWinner,
                                        onClick = onOpenResults
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    LastRacePodiumCard(podium = data.lastRacePodium, onClick = onOpenResults)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
