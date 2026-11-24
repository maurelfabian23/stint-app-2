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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.theme.F1Carbon
import com.stint.core.designsystem.theme.F1CardBorderDark
import com.stint.core.designsystem.theme.F1DarkAsphalt
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.CarPositionPoint
import com.stint.core.model.DriverLiveTiming
import com.stint.feature.livetiming.component.circuit.CircuitLayout
import com.stint.feature.livetiming.component.circuit.CircuitLayoutRegistry
import com.stint.feature.livetiming.component.circuit.TrackPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

val DefaultCircuitCoordinates: List<TrackPoint> get() = CircuitLayoutRegistry.DefaultLayout.trackPoints

/**
 * 2D Canvas-based circuit map for live telemetry tracking.
 *
 * Renders the track layout with realistic sectors and DRS zones, animates car positions
 * smoothly along the circuit, highlights the race leader and selected driver with glowing/pulsing halos,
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
    circuitId: String = "",
    modifier: Modifier = Modifier
) {
    val circuitLayout = remember(circuitId, circuitName) {
        CircuitLayoutRegistry.forCircuit(circuitId, circuitName)
    }
    val activeTrackPoints = circuitLayout.trackPoints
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

    // Compute raw OpenF1 bounding box for normalization fallback
    val rawBounds = remember(carPositions) {
        val nonZero = carPositions.values.filter { it.normalizedX == 0f && (it.x != 0f || it.y != 0f) }
        if (nonZero.size >= 3) {
            val minX = nonZero.minOf { it.x }
            val maxX = nonZero.maxOf { it.x }
            val minY = nonZero.minOf { it.y }
            val maxY = nonZero.maxOf { it.y }
            RawBounds(minX, maxX, minY, maxY)
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(F1DarkAsphalt)
            .border(1.dp, F1CardBorderDark, RoundedCornerShape(16.dp))
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            // Inner padding to ensure markers and track strokes are never clipped
            val paddingPx = with(density) { 36.dp.toPx() }

            val minX = remember(activeTrackPoints) { activeTrackPoints.minOfOrNull { it.x } ?: 0.07f }
            val maxX = remember(activeTrackPoints) { activeTrackPoints.maxOfOrNull { it.x } ?: 0.87f }
            val minY = remember(activeTrackPoints) { activeTrackPoints.minOfOrNull { it.y } ?: 0.12f }
            val maxY = remember(activeTrackPoints) { activeTrackPoints.maxOfOrNull { it.y } ?: 0.84f }

            val trackW = (maxX - minX).coerceAtLeast(0.01f)
            val trackH = (maxY - minY).coerceAtLeast(0.01f)

            val availW = (widthPx - 2 * paddingPx).coerceAtLeast(1f)
            val availH = (heightPx - 2 * paddingPx).coerceAtLeast(1f)

            val scale = minOf(availW / trackW, availH / trackH)
            val offsetX = paddingPx + (availW - trackW * scale) / 2f - minX * scale
            val offsetY = paddingPx + (availH - trackH * scale) / 2f - minY * scale

            fun toCanvasOffset(normX: Float, normY: Float): Offset {
                return Offset(normX * scale + offsetX, normY * scale + offsetY)
            }

            // Map track points to canvas pixel offsets
            val canvasTrackPoints = remember(widthPx, heightPx, activeTrackPoints) {
                activeTrackPoints.map { toCanvasOffset(it.x, it.y) }
            }

            // Smooth track path
            val trackPath = remember(canvasTrackPoints) {
                buildCatmullRomClosedPath(canvasTrackPoints)
            }

            // DRS paths
            val drsPaths = remember(canvasTrackPoints, activeTrackPoints) {
                findDrsSubPaths(activeTrackPoints, canvasTrackPoints)
            }

            // Smooth animated pixel positions for each driver using animateFloatAsState for X and Y
            // remember: a new map on every recomposition would also restart the tap detector below
            // (it is keyed on this map) and drop the gesture in progress.
            val animatedPositionStates = remember { mutableMapOf<Int, Pair<State<Float>, State<Float>>>() }

            drivers.forEach { driver ->
                key(driver.driverNumber) {
                    val rawTarget = calculateTargetCoordinate(
                        driver = driver,
                        carPosition = carPositions[driver.driverNumber],
                        rawBounds = rawBounds,
                        circuitLayout = circuitLayout
                    )
                    val targetPx = toCanvasOffset(rawTarget.first, rawTarget.second)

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
                R.plurals.livetiming_map_description, drivers.size, circuitLayout.name, drivers.size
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
                // 1. Draw track bed (charcoal gravel run-off & track base)
                drawPath(
                    path = trackPath,
                    color = TrackAsphaltBed,
                    style = Stroke(
                        width = 18.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // 2. Draw asphalt surface
                drawPath(
                    path = trackPath,
                    color = TrackAsphaltSurface,
                    style = Stroke(
                        width = 12.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // 3. Draw subtle sector boundary coloring along track
                drawSectorOverlays(
                    points = canvasTrackPoints,
                    meta = activeTrackPoints
                )

                // 4. Draw DRS Zones with luminous glow
                drsPaths.forEach { drsPath ->
                    // Ambient glow
                    drawPath(
                        path = drsPath,
                        color = DrsZoneGlow.copy(alpha = 0.35f),
                        style = Stroke(
                            width = 16.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    // Core neon line
                    drawPath(
                        path = drsPath,
                        color = DrsZoneGlow,
                        style = Stroke(
                            width = 4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // 5. Centerline
                drawPath(
                    path = trackPath,
                    color = TrackCenterlineColor,
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // 6. Draw Start/Finish Line & Sector Split Badges
                drawSectorDivisionMarkers(
                    canvasPoints = canvasTrackPoints,
                    meta = activeTrackPoints,
                    textMeasurer = textMeasurer
                )

                // 7. Draw track direction arrow
                drawTrackDirectionArrow(canvasTrackPoints)

                // 8. Draw Cars (Non-selected first, then P1 leader, then selected driver on top)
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
            Column {
                Text(
                    text = circuitLayout.name.uppercase(),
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
                        contentDescription = stringResource(R.string.livetiming_map_direction),
                        tint = DrsZoneGlow,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = stringResource(if (circuitLayout.isClockwise) R.string.livetiming_map_clockwise else R.string.livetiming_map_counterclockwise),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Bottom Left Legend Overlay (DRS, S1, S2, S3)
        Surface(
            color = F1Carbon.copy(alpha = 0.90f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, F1CardBorderDark),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // DRS Indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 14.dp, height = 4.dp)
                            .background(DrsZoneGlow, CircleShape)
                    )
                    Text(
                        text = "DRS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = DrsZoneGlow
                    )
                }

                // Sector 1
                LegendSectorDot(color = Sector1Color, label = "S1")
                // Sector 2
                LegendSectorDot(color = Sector2Color, label = "S2")
                // Sector 3
                LegendSectorDot(color = Sector3Color, label = "S3")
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
