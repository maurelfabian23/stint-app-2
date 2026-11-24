package com.stint.feature.livetiming

import com.stint.feature.livetiming.component.progressLabel
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import com.stint.core.designsystem.component.userMessage
import com.stint.core.designsystem.R
import androidx.compose.ui.res.stringResource
import android.annotation.SuppressLint
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.stint.core.designsystem.component.LiveBadge
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.model.RealtimeConnectionState
import com.stint.feature.livetiming.component.CircuitMapView
import com.stint.feature.livetiming.component.DriverTelemetrySheet
import com.stint.feature.livetiming.component.InterSessionView
import com.stint.feature.livetiming.component.PostWeekendView
import com.stint.feature.livetiming.component.PreWeekendView
import com.stint.feature.livetiming.component.RaceControlBanner
import com.stint.feature.livetiming.component.TimingTower

/** Width from which map and timing tower are shown side by side. */
private val SIDE_BY_SIDE_MIN_WIDTH: Dp = 600.dp

/**
 * Main Live Timing screen composable supporting all 4 Grand Prix lifecycle phases:
 * - Pre-Weekend: Track hero card, technical specs, countdown timer & weekend schedule.
 * - Live Session: Real-time split-view with RaceControlBanner, CircuitMapView and TimingTower
 *   (stacked 42% / 58% on narrow screens, side by side from [SIDE_BY_SIDE_MIN_WIDTH]).
 * - Inter-Session: Next session countdown and completed session classifications.
 * - Post-Weekend: Official podium celebration and race classification.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnusedCrossfadeTargetStateParameter") // crossfade keyed by state kind on purpose: see below
@Composable
fun LiveTimingScreen(
    modifier: Modifier = Modifier,
    isPageVisible: Boolean = true,
    viewModel: LiveTimingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val radioPlayer = rememberRadioPlayer()

    // Pause the live socket whenever this page is not the one on screen (e.g. user swiped to Calendar).
    LaunchedEffect(isPageVisible) {
        viewModel.setPageVisible(isPageVisible)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onLifecyclePause()
                Lifecycle.Event.ON_START -> viewModel.onLifecycleResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(com.stint.feature.livetiming.R.string.livetiming_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                },
                actions = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val isLive = (uiState as? LiveTimingUiState.LiveSession)?.isLive == true
                        if (isLive) {
                            // Say so when the live stream is not actually connected: the numbers on
                            // screen are then a snapshot, not a moving feed.
                            val connection = (uiState as? LiveTimingUiState.LiveSession)?.connectionState
                            if (connection != null && connection != RealtimeConnectionState.CONNECTED) {
                                ConnectionChip(connection)
                            }
                            LiveBadge()
                        }
                        IconButton(onClick = viewModel::refresh) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(com.stint.feature.livetiming.R.string.livetiming_refresh),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) { innerPadding ->
        // Key the crossfade by the *kind* of state (Loading/Success/Error...), not by the whole object:
        // keying by value would replay a full-screen crossfade on every live update / month change.
        Crossfade(
            targetState = uiState::class,
            label = "live_timing_phase_transition",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { _ ->
            val state = uiState
            when (state) {
                is LiveTimingUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = F1Red,
                                modifier = Modifier.size(44.dp),
                                strokeWidth = 3.5.dp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(com.stint.feature.livetiming.R.string.livetiming_syncing),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is LiveTimingUiState.UpcomingSession -> {
                    val nextSession = remember(state.nextSession) { state.nextSession.toSession() }
                    val schedule = remember(state.sessionsSchedule) { state.sessionsSchedule.map { it.toSession() } }
                    PreWeekendView(
                        grandPrix = state.grandPrix,
                        nextSession = nextSession,
                        sessionsSchedule = schedule,
                        circuitSpecs = state.circuitSpecs,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is LiveTimingUiState.InterSession -> {
                    InterSessionView(
                        grandPrix = state.grandPrix,
                        nextSession = state.nextSession,
                        completedSessions = state.completedSessions,
                        selectedSessionResults = state.selectedSessionResults,
                        selectedSessionId = state.selectedSessionId,
                        onSelectSession = viewModel::selectCompletedSession,
                        isLoadingResults = state.isLoadingResults,
                        resultsError = state.resultsError,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is LiveTimingUiState.LiveSession -> {
                    val latestEvent = state.sessionData.raceControl.lastOrNull()
                    val banner: @Composable (Modifier) -> Unit = { bannerModifier ->
                        // Race Control: flags, session progress, weather
                        RaceControlBanner(
                            status = state.sessionData.raceStatus,
                            lapOrTimeString = state.sessionData.progressLabel(),
                            weather = state.sessionData.weather,
                            recentEvent = latestEvent,
                            modifier = bannerModifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    val circuitMap: @Composable (Modifier) -> Unit = { mapModifier ->
                        // Circuit 2D telemetry map
                        Box(
                            modifier = mapModifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            CircuitMapView(
                                carPositions = state.sessionData.carPositions,
                                drivers = state.sessionData.drivers,
                                selectedDriverNumber = state.selectedDriver?.driverNumber,
                                onDriverClicked = viewModel::selectDriver,
                                onDriverDismissed = viewModel::dismissDriverDetails,
                                circuitName = state.circuitName,
                                circuitId = state.circuitId,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    val timingTower: @Composable (Modifier) -> Unit = { towerModifier ->
                        // 22-driver timing tower
                        Box(modifier = towerModifier.fillMaxWidth()) {
                            TimingTower(
                                drivers = state.sessionData.drivers,
                                onDriverClicked = viewModel::selectDriver,
                                selectedDriverNumber = state.selectedDriver?.driverNumber,
                                sessionType = state.sessionData.sessionType,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Landscape phones and tablets: map and tower side by side. Stacked, a landscape
                    // phone has barely ~150dp of height left for both after the banner.
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        if (maxWidth >= SIDE_BY_SIDE_MIN_WIDTH) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Column(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                                    banner(Modifier)
                                    circuitMap(Modifier.weight(1f))
                                }
                                timingTower(Modifier.weight(0.55f).fillMaxHeight().padding(top = 4.dp))
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                banner(Modifier)
                                circuitMap(Modifier.weight(0.42f))
                                timingTower(Modifier.weight(0.58f).padding(top = 4.dp))
                            }
                        }
                    }

                    // Interactive Driver Deep Telemetry & Team Radio Bottom Sheet
                    if (state.selectedDriver != null) {
                        // Stop any playing radio when the sheet is dismissed.
                        DisposableEffect(Unit) { onDispose { radioPlayer.stop() } }
                        DriverTelemetrySheet(
                            driver = state.selectedDriver.copy(
                                telemetry = state.selectedDriverTelemetry ?: state.selectedDriver.telemetry
                            ),
                            onDismiss = viewModel::dismissDriverDetails,
                            radioClips = state.selectedDriverRadios,
                            playingUrl = radioPlayer.playingUrl,
                            onPlayAudio = { clip -> radioPlayer.toggle(clip.audioUrl) }
                        )
                    }
                }

                is LiveTimingUiState.PostWeekend -> {
                    PostWeekendView(
                        grandPrix = state.grandPrix,
                        podium = state.podium,
                        fullResults = state.fullResults,
                        fastestLap = state.fastestLap,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is LiveTimingUiState.Error -> {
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
                                modifier = Modifier.size(54.dp),
                                tint = F1Red
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(com.stint.feature.livetiming.R.string.livetiming_error_title),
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
                            Button(
                                onClick = viewModel::refresh,
                                colors = ButtonDefaults.buttonColors(containerColor = F1Red)
                            ) {
                                Text(stringResource(com.stint.core.designsystem.R.string.action_retry))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Why the "LIVE" data may not be moving: connecting, reconnecting or no stream at all. */
@Composable
private fun ConnectionChip(state: RealtimeConnectionState, modifier: Modifier = Modifier) {
    val label = when (state) {
        RealtimeConnectionState.CONNECTING -> stringResource(R.string.connection_connecting)
        RealtimeConnectionState.RECONNECTING -> stringResource(R.string.connection_reconnecting)
        RealtimeConnectionState.DISCONNECTED -> stringResource(R.string.connection_disconnected)
        RealtimeConnectionState.CONNECTED -> return
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(end = 8.dp)
    )
}
