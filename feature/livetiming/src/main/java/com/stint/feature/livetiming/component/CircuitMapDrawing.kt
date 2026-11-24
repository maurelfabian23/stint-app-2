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

// Official F1 Sector Colors
internal val Sector1Color = Color(0xFF00E5FF) // Electric Cyan
internal val Sector2Color = Color(0xFFFFD600) // Neon Yellow/Gold
internal val Sector3Color = Color(0xFFE040FB) // Vivid Magenta
internal val DrsZoneGlow = Color(0xFF00F5D4)  // Neon Emerald Cyan
internal val TrackAsphaltBed = Color(0xFF1E212B)
internal val TrackAsphaltSurface = Color(0xFF2C2F3D)
internal val TrackCenterlineColor = Color(0x33FFFFFF)

internal fun DrawScope.drawCarMarker(
    center: Offset,
    driver: DriverLiveTiming,
    teamColor: Color,
    isLeader: Boolean,
    isSelected: Boolean,
    pulseScale: Float,
    pulseAlpha: Float,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    val markerRadius = 13.dp.toPx()

    // 1. Highlight ring for selected driver (Pulsing ring)
    if (isSelected) {
        drawCircle(
            color = teamColor.copy(alpha = pulseAlpha),
            radius = markerRadius * pulseScale,
            center = center,
            style = Stroke(width = 3.dp.toPx())
        )
        drawCircle(
            color = Color.White,
            radius = markerRadius + 3.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
    }

    // 2. Halo / Gold ring for P1 Leader
    if (isLeader) {
        drawCircle(
            color = F1GoldAccent.copy(alpha = 0.25f),
            radius = markerRadius + 5.dp.toPx(),
            center = center
        )
        drawCircle(
            color = F1GoldAccent,
            radius = markerRadius + 3.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
    }

    // 3. Drop shadow / dark outline around marker
    drawCircle(
        color = Color(0xAA000000),
        radius = markerRadius + 1.5.dp.toPx(),
        center = center
    )

    // 4. Team Color Marker Fill
    drawCircle(
        color = teamColor,
        radius = markerRadius,
        center = center
    )

    // 5. Marker inner border
    drawCircle(
        color = Color(0xFF15151E),
        radius = markerRadius,
        center = center,
        style = Stroke(width = 1.8.dp.toPx())
    )

    // 6. Driver Number / Code inside marker
    val textToDraw = if (driver.driverNumber > 0) driver.driverNumber.toString() else driver.code
    val isLightTeam = teamColor.luminance() > 0.42f
    val textColor = if (isLightTeam) Color(0xFF121216) else Color.White

    val measured = textMeasurer.measure(
        text = textToDraw,
        style = TextStyle(
            fontFamily = GoogleSansFlexFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (textToDraw.length > 2) 8.sp else 10.sp,
            color = textColor
        )
    )

    drawText(
        textLayoutResult = measured,
        topLeft = Offset(
            x = center.x - measured.size.width / 2f,
            y = center.y - measured.size.height / 2f
        )
    )
}

/**
 * Draws sector color accents along the track.
 */
internal fun DrawScope.drawSectorOverlays(
    points: List<Offset>,
    meta: List<TrackPoint>
) {
    if (points.size < 2) return
    val n = points.size

    for (i in 0 until n) {
        val p1 = points[i]
        val p2 = points[(i + 1) % n]
        val sector = meta[i].sector

        val color = when (sector) {
            1 -> Sector1Color.copy(alpha = 0.20f)
            2 -> Sector2Color.copy(alpha = 0.20f)
            else -> Sector3Color.copy(alpha = 0.20f)
        }

        drawLine(
            color = color,
            start = p1,
            end = p2,
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Draws Start/Finish chequered line and Sector split markers (S2, S3).
 */
internal fun DrawScope.drawSectorDivisionMarkers(
    canvasPoints: List<Offset>,
    meta: List<TrackPoint>,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    val n = canvasPoints.size
    if (n < 4) return

    for (i in 0 until n) {
        val curr = meta[i]
        val next = meta[(i + 1) % n]

        // Start / Finish Line
        if (curr.isStartFinish) {
            val p0 = canvasPoints[(i - 1 + n) % n]
            val p1 = canvasPoints[i]
            val p2 = canvasPoints[(i + 1) % n]
            val dx = p2.x - p0.x
            val dy = p2.y - p0.y
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val nx = -dy / len
            val ny = dx / len

            val halfW = 10.dp.toPx()
            drawLine(
                color = Color.White,
                start = Offset(p1.x - nx * halfW, p1.y - ny * halfW),
                end = Offset(p1.x + nx * halfW, p1.y + ny * halfW),
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Square
            )

            val text = textMeasurer.measure(
                text = "FINISH",
                style = TextStyle(
                    fontFamily = GoogleSansFlexFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 7.5.sp,
                    color = Color.White
                )
            )
            drawText(
                textLayoutResult = text,
                topLeft = Offset(p1.x - text.size.width / 2f, p1.y + 12.dp.toPx())
            )
        }

        // Sector 1 -> Sector 2 Boundary
        if (curr.sector == 1 && next.sector == 2) {
            drawSectorSplit(canvasPoints, i, n, "S2", Sector2Color, textMeasurer)
        }

        // Sector 2 -> Sector 3 Boundary
        if (curr.sector == 2 && next.sector == 3) {
            drawSectorSplit(canvasPoints, i, n, "S3", Sector3Color, textMeasurer)
        }
    }
}

internal fun DrawScope.drawSectorSplit(
    canvasPoints: List<Offset>,
    index: Int,
    n: Int,
    label: String,
    color: Color,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    val p0 = canvasPoints[(index - 1 + n) % n]
    val p1 = canvasPoints[index]
    val p2 = canvasPoints[(index + 1) % n]

    val dx = p2.x - p0.x
    val dy = p2.y - p0.y
    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
    val nx = -dy / len
    val ny = dx / len

    val halfW = 9.dp.toPx()
    drawLine(
        color = color,
        start = Offset(p1.x - nx * halfW, p1.y - ny * halfW),
        end = Offset(p1.x + nx * halfW, p1.y + ny * halfW),
        strokeWidth = 2.5.dp.toPx()
    )

    val badge = textMeasurer.measure(
        text = label,
        style = TextStyle(
            fontFamily = GoogleSansFlexFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = color
        )
    )
    drawText(
        textLayoutResult = badge,
        topLeft = Offset(p1.x + nx * (halfW + 4.dp.toPx()), p1.y + ny * (halfW + 4.dp.toPx()))
    )
}

/**
 * Draws a subtle track direction chevron on the main straight.
 */
internal fun DrawScope.drawTrackDirectionArrow(canvasPoints: List<Offset>) {
    if (canvasPoints.size < 5) return
    val p1 = canvasPoints[3]
    val p2 = canvasPoints[4]

    val angle = atan2(p2.y - p1.y, p2.x - p1.x)
    val arrowLen = 8.dp.toPx()
    val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)

    val leftWing = Offset(
        mid.x - arrowLen * cos(angle - 0.5f),
        mid.y - arrowLen * sin(angle - 0.5f)
    )
    val rightWing = Offset(
        mid.x - arrowLen * cos(angle + 0.5f),
        mid.y - arrowLen * sin(angle + 0.5f)
    )

    drawLine(
        color = Color(0x66FFFFFF),
        start = leftWing,
        end = mid,
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0x66FFFFFF),
        start = rightWing,
        end = mid,
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
}

// ---------------------------------------------------------------------------
// Path Building & Coordinates Math
// ---------------------------------------------------------------------------

internal data class RawBounds(val minX: Float, val maxX: Float, val minY: Float, val maxY: Float)

/**
 * Calculates the target normalized coordinate (x, y) for a driver.
 */
internal fun calculateTargetCoordinate(
    driver: DriverLiveTiming,
    carPosition: CarPositionPoint?,
    rawBounds: RawBounds?,
    circuitLayout: CircuitLayout
): Pair<Float, Float> {
    val trackPoints = circuitLayout.trackPoints
    if (trackPoints.isEmpty()) return 0.5f to 0.5f

    // 1. Raw OpenF1 coordinates from telemetry if available
    if (carPosition != null && rawBounds != null && (carPosition.x != 0f || carPosition.y != 0f)) {
        val spanX = (rawBounds.maxX - rawBounds.minX).coerceAtLeast(1f)
        val spanY = (rawBounds.maxY - rawBounds.minY).coerceAtLeast(1f)
        val normX = 0.08f + ((carPosition.x - rawBounds.minX) / spanX) * 0.78f
        val normY = 0.12f + ((carPosition.y - rawBounds.minY) / spanY) * 0.72f
        return normX to normY
    }

    // 2. If driver is in pits: dock to pit lane
    if (driver.inPit && circuitLayout.pitLanePoints.isNotEmpty()) {
        val pitIdx = (driver.position - 1).coerceIn(0, circuitLayout.pitLanePoints.lastIndex)
        val pit = circuitLayout.pitLanePoints[pitIdx]
        return pit.x to pit.y
    }

    // 3. Stagger strictly along the actual circuit polyline based on position and direction
    val pos = driver.position.coerceIn(1, 24)
    val total = trackPoints.size
    val fraction = if (circuitLayout.isClockwise) {
        ((0.74f - (pos - 1) * 0.041f) % 1.0f + 1.0f) % 1.0f
    } else {
        ((0.26f + (pos - 1) * 0.041f) % 1.0f + 1.0f) % 1.0f
    }
    val index = (fraction * total).toInt().coerceIn(0, total - 1)
    val nextIndex = (index + 1) % total
    val subFraction = (fraction * total) - index

    val pA = trackPoints[index]
    val pB = trackPoints[nextIndex]

    val interpX = pA.x + (pB.x - pA.x) * subFraction
    val interpY = pA.y + (pB.y - pA.y) * subFraction

    return interpX to interpY
}

/**
 * Generates a smooth closed Catmull-Rom spline path through a list of points.
 */
internal fun buildCatmullRomClosedPath(points: List<Offset>): Path {
    val path = Path()
    val n = points.size
    if (n < 3) return path

    path.moveTo(points[0].x, points[0].y)

    for (i in 0 until n) {
        val p0 = points[(i - 1 + n) % n]
        val p1 = points[i]
        val p2 = points[(i + 1) % n]
        val p3 = points[(i + 2) % n]

        // Tension = 0.5 (standard Catmull-Rom spline)
        val c1x = p1.x + (p2.x - p0.x) / 6f
        val c1y = p1.y + (p2.y - p0.y) / 6f
        val c2x = p2.x - (p3.x - p1.x) / 6f
        val c2y = p2.y - (p3.y - p1.y) / 6f

        path.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
    }

    path.close()
    return path
}

/**
 * Extracts smooth open spline segments where DRS is enabled.
 */
internal fun findDrsSubPaths(
    metaPoints: List<TrackPoint>,
    canvasPoints: List<Offset>
): List<Path> {
    val n = metaPoints.size
    if (n < 3) return emptyList()

    val segments = mutableListOf<List<Int>>()
    var currentSegment = mutableListOf<Int>()

    // Identify contiguous DRS indices (accounting for loop wraparound)
    for (i in 0 until n) {
        if (metaPoints[i].isDrs) {
            currentSegment.add(i)
        } else {
            if (currentSegment.size >= 2) {
                segments.add(currentSegment)
            }
            currentSegment = mutableListOf()
        }
    }
    if (currentSegment.size >= 2) {
        segments.add(currentSegment)
    }

    // Merge wrap-around segment if start (0) and end (n-1) are both DRS
    if (segments.size > 1 && segments.first().first() == 0 && segments.last().last() == n - 1) {
        val merged = segments.last() + segments.first()
        segments.removeAt(segments.lastIndex)
        segments[0] = merged
    }

    return segments.map { indices ->
        val path = Path()
        val first = indices.first()
        path.moveTo(canvasPoints[first].x, canvasPoints[first].y)

        for (k in 0 until indices.size - 1) {
            val i1 = indices[k]
            val i2 = indices[k + 1]

            val p0 = canvasPoints[(i1 - 1 + n) % n]
            val p1 = canvasPoints[i1]
            val p2 = canvasPoints[i2]
            val p3 = canvasPoints[(i2 + 1) % n]

            val c1x = p1.x + (p2.x - p0.x) / 6f
            val c1y = p1.y + (p2.y - p0.y) / 6f
            val c2x = p2.x - (p3.x - p1.x) / 6f
            val c2y = p2.y - (p3.y - p1.y) / 6f

            path.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
        }
        path
    }
}
