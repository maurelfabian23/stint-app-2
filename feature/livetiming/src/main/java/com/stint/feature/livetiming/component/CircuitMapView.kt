package com.stint.feature.livetiming.component

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.stint.feature.livetiming.R
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.component.OutlineFit
import com.stint.core.designsystem.component.drawCircuitTrack
import com.stint.core.designsystem.theme.F1Carbon
import com.stint.core.designsystem.theme.SectorColors
import com.stint.core.designsystem.theme.F1CardBorderDark
import com.stint.core.designsystem.theme.F1DarkAsphalt
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.CarPositionPoint
import com.stint.core.model.CircuitOutline
import com.stint.core.model.DriverLiveTiming

/**
 * 2D Canvas-based circuit map for live telemetry tracking.
 *
 * Renders the real outline of the circuit by sectors, animates the car positions, highlights the race leader and selected driver with glowing/pulsing halos,
 * and enables interactive tap gestures to inspect driver details.
 */
@Composable
fun CircuitMapView(
    carPositions: Map<Int, CarPositionPoint>,
    drivers: List<DriverLiveTiming>,
    selectedDriverNumber: Int? = null,
    onDriverClicked: (DriverLiveTiming) -> Unit = {},
    onDriverDismissed: () -> Unit = {},
    circuitName: String = "Circuito Internacional",
    circuit: CircuitOutline? = null,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    // Pulsing ring of the selected driver. It only exists while a driver is selected: an infinite
    // animation with nothing to pulse would still invalidate (redraw) the whole map every frame.
    val infiniteTransition = if (selectedDriverNumber != null) rememberInfiniteTransition(label = "pulse_transition") else null
    val pulseScaleState = infiniteTransition?.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val pulseAlphaState = infiniteTransition?.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(F1DarkAsphalt)
            .border(1.dp, F1CardBorderDark, RoundedCornerShape(16.dp))
    ) {
        if (circuit == null) {
            // No outline for this circuit: say so instead of drawing a made-up one.
            Text(
                text = stringResource(R.string.livetiming_map_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            )
        } else BoxWithConstraints(
            // Keeps the track clear of the title and the legend drawn over the map.
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 44.dp, bottom = 36.dp)
        ) {
            val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            // Inner padding to ensure markers and track strokes are never clipped
            val paddingPx = with(density) { 20.dp.toPx() }
            val fit = remember(widthPx, heightPx, circuit) {
                OutlineFit(circuit, Size(widthPx, heightPx), paddingPx)
            }
            val canvasTrackPoints = remember(fit) { circuit.points.map(fit::toOffset) }

            // Smooth animated pixel positions for each driver using animateFloatAsState for X and Y
            // remember: a new map on every recomposition would also restart the tap detector below
            // (it is keyed on this map) and drop the gesture in progress.
            val animatedPositionStates = remember { mutableMapOf<Int, Pair<State<Float>, State<Float>>>() }

            drivers.forEach { driver ->
                key(driver.driverNumber) {
                    val targetPx = fit.toOffset(
                        calculateTargetCoordinate(driver, carPositions[driver.driverNumber], circuit)
                    )

                    val animX = animateFloatAsState(
                        targetValue = targetPx.x,
                        animationSpec = tween(durationMillis = 750, easing = LinearEasing),
                        label = "car_x_${driver.driverNumber}"
                    )
                    val animY = animateFloatAsState(
                        targetValue = targetPx.y,
                        animationSpec = tween(durationMillis = 750, easing = LinearEasing),
                        label = "car_y_${driver.driverNumber}"
                    )

                    animatedPositionStates[driver.driverNumber] = animX to animY
                }
            }

            // Canvas drawing layer
            val mapDescription = pluralStringResource(
                R.plurals.livetiming_map_description, drivers.size, circuitName, drivers.size
            )
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    // The canvas is a drawing: describe it once; the timing tower lists every driver.
                    .semantics { contentDescription = mapDescription }
                    .pointerInput(drivers, animatedPositionStates) {
                        detectTapGestures { tapOffset ->
                            val hitRadius = 26.dp.toPx()
                            val hitRadiusSq = hitRadius * hitRadius
                            var closest: DriverLiveTiming? = null
                            var minDistSq = Float.MAX_VALUE

                            drivers.forEach { driver ->
                                val (xState, yState) = animatedPositionStates[driver.driverNumber] ?: return@forEach
                                val dx = tapOffset.x - xState.value
                                val dy = tapOffset.y - yState.value
                                val distSq = dx * dx + dy * dy
                                if (distSq <= hitRadiusSq && distSq < minDistSq) {
                                    minDistSq = distSq
                                    closest = driver
                                }
                            }

                            closest?.let { onDriverClicked(it) }
                        }
                    }
            ) {
                drawCircuitTrack(circuit, canvasTrackPoints, textMeasurer)

                // Cars: (Non-selected first, then P1 leader, then selected driver on top)
                val sortedDrivers = drivers.sortedWith(
                    compareBy<DriverLiveTiming> { it.driverNumber == selectedDriverNumber }
                        .thenBy { it.position == 1 }
                )

                sortedDrivers.forEach { driver ->
                    val (xState, yState) = animatedPositionStates[driver.driverNumber] ?: return@forEach
                    val pos = Offset(xState.value, yState.value)
                    val isSelected = (selectedDriverNumber == driver.driverNumber)
                    val isLeader = (driver.position == 1)
                    val teamColor = TeamColors.forConstructor(driver.constructorId)

                    drawCarMarker(
                        center = pos,
                        driver = driver,
                        teamColor = teamColor,
                        isLeader = isLeader,
                        isSelected = isSelected,
                        pulseScale = pulseScaleState?.value ?: 1f,
                        pulseAlpha = pulseAlphaState?.value ?: 0f,
                        textMeasurer = textMeasurer
                    )
                }
            }
        }

        // Top Header: Circuit Title & Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    text = circuitName.uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = GoogleSansFlexFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.livetiming_map_title),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = GoogleSansFlexFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Direction & Status Pill
            if (circuit != null) {
                Surface(
                    color = F1Carbon.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, F1CardBorderDark)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = null,
                            tint = SectorColors.S1,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(
                                if (circuit.isClockwise) {
                                    R.string.livetiming_map_clockwise
                                } else {
                                    R.string.livetiming_map_counterclockwise
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Bottom Left Legend Overlay (S1, S2, S3) and where the shape comes from
        if (circuit != null) {
            Surface(
                color = F1Carbon.copy(alpha = 0.90f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, F1CardBorderDark),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 12.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    if (circuit.sectorStarts.size == 3) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LegendSectorDot(color = SectorColors.S1, label = "S1")
                            LegendSectorDot(color = SectorColors.S2, label = "S2")
                            LegendSectorDot(color = SectorColors.S3, label = "S3")
                        }
                    }
                    Text(
                        text = "OpenF1 · CC BY-NC-SA 4.0",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Selected Driver HUD Card (if a driver is selected)
        selectedDriverNumber?.let { selNum ->
            val selDriver = drivers.firstOrNull { it.driverNumber == selNum }
            if (selDriver != null) {
                SelectedDriverHudCard(
                    driver = selDriver,
                    onDismiss = onDriverDismissed,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun LegendSectorDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                // unslop-anything-ignore status-dot — track sector legend swatch
                .size(6.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * HUD Card showing real-time stats for the selected driver.
 */
@Composable
private fun SelectedDriverHudCard(
    driver: DriverLiveTiming,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val teamColor = TeamColors.forConstructor(driver.constructorId)

    Surface(
        color = F1Carbon.copy(alpha = 0.95f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, teamColor.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Team color bar
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 28.dp)
                    .background(teamColor, RoundedCornerShape(2.dp))
            )

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "P${driver.position}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = if (driver.position == 1) F1GoldAccent else Color.White
                        )
                    )
                    Text(
                        text = "${driver.code} #${driver.driverNumber}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }

                val speedStr = driver.telemetry?.let { "${it.speed} km/h | G${it.gear}" }
                    ?: driver.gapToLeader
                    ?: driver.constructorName

                Text(
                    text = speedStr,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            // 48dp touch target (the glyph itself stays small).
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.livetiming_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Canvas Drawing Helpers
// ---------------------------------------------------------------------------
