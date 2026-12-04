package com.stint.feature.livetiming.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.model.CarPositionPoint
import com.stint.core.model.CircuitOutline
import com.stint.core.model.CircuitPoint
import com.stint.core.model.DriverLiveTiming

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

// ---------------------------------------------------------------------------
// Car coordinates
// ---------------------------------------------------------------------------

/**
 * Where to draw a car, in the outline's box.
 *
 * With coordinates from the feed it is the car's real position. Without them the cars are spread
 * along the track in race order (leader at the line), which shows the order, not their location.
 */
internal fun calculateTargetCoordinate(
    driver: DriverLiveTiming,
    carPosition: CarPositionPoint?,
    circuit: CircuitOutline
): CircuitPoint {
    if (carPosition != null && (carPosition.x != 0f || carPosition.y != 0f)) {
        return circuit.transform.apply(carPosition.x, carPosition.y)
    }

    val points = circuit.points
    if (points.isEmpty()) return CircuitPoint(circuit.width / 2f, circuit.height / 2f)
    val position = driver.position.coerceIn(1, 24)
    val fraction = (1f - (position - 1) * 0.041f) % 1f
    return points[(fraction * points.size).toInt().coerceIn(0, points.lastIndex)]
}
