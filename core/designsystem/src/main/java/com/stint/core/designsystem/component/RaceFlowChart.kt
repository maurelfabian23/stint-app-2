package com.stint.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.motion.MotionTokens
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.LapChart
import com.stint.core.model.LapChartDriver
import kotlin.math.roundToInt

private val RowHeight = 18.dp
private val AxisHeight = 22.dp
private val LeftGutter = 24.dp
private val RightGutter = 26.dp

/** Pixel position of laps and places for one canvas size. */
private class ChartScale(
    private val left: Float,
    right: Float,
    width: Float,
    val rowHeight: Float,
    private val totalLaps: Int
) {
    private val lapWidth = (width - left - right) / totalLaps.coerceAtLeast(1)
    fun x(lap: Int): Float = left + lap * lapWidth
    fun y(position: Int): Float = (position - 0.5f) * rowHeight
    fun lapAt(x: Float): Int = ((x - left) / lapWidth).roundToInt().coerceIn(0, totalLaps)
    fun positionAt(y: Float): Float = y / rowHeight + 0.5f
}

/**
 * "Race flow": one line per driver with their position at the end of every lap. Dots are pit stops,
 * a cross marks where a driver stopped running and the number on the right where they finished.
 *
 * @param highlighted drivers to emphasise (the rest are faded); empty = all equal.
 * @param startLabel axis label of the starting grid.
 * @param animateEntry draws the lines progressively once; [onEntryAnimated] reports it was done.
 */
@Composable
fun RaceFlowChart(
    chart: LapChart,
    highlighted: Set<String>,
    onDriverTapped: (String) -> Unit,
    contentDescription: String,
    startLabel: String,
    modifier: Modifier = Modifier,
    animateEntry: Boolean = true,
    onEntryAnimated: () -> Unit = {}
) {
    val rows = remember(chart) { rowCount(chart) }
    val dashed = remember(chart) { dashedDriverIds(chart) }
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val background = MaterialTheme.colorScheme.background
    val guide = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val currentOnTap by rememberUpdatedState(onDriverTapped)

    val progress = remember(chart) { Animatable(if (animateEntry) 0f else 1f) }
    LaunchedEffect(chart) {
        if (progress.value < 1f) {
            progress.animateTo(1f, MotionTokens.gentleSpring())
            onEntryAnimated()
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(RowHeight * rows + AxisHeight)
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(chart) {
                detectTapGestures { tap ->
                    val scale = ChartScale(
                        LeftGutter.toPx(), RightGutter.toPx(), size.width.toFloat(), RowHeight.toPx(), chart.totalLaps
                    )
                    nearestDriver(chart, scale.lapAt(tap.x), scale.positionAt(tap.y))?.let { currentOnTap(it) }
                }
            }
    ) {
        val scale = ChartScale(
            LeftGutter.toPx(), RightGutter.toPx(), size.width, RowHeight.toPx(), chart.totalLaps
        )
        drawAxes(scale, rows, chart.totalLaps, startLabel, textMeasurer, axisStyle, guide)

        // Highlighted drivers are drawn last, on top of the rest.
        val ordered = chart.drivers.sortedBy { it.driverId in highlighted }
        clipRect(right = scale.x(0) + (scale.x(chart.totalLaps) - scale.x(0)) * progress.value + 4.dp.toPx()) {
            ordered.forEach { driver ->
                val faded = highlighted.isNotEmpty() && driver.driverId !in highlighted
                drawDriver(
                    driver = driver,
                    scale = scale,
                    color = TeamColors.forConstructor(driver.constructorId).copy(alpha = if (faded) 0.12f else 1f),
                    background = background,
                    dashed = driver.driverId in dashed,
                    emphasised = driver.driverId in highlighted,
                    faded = faded
                )
            }
        }

        if (progress.value >= 1f) {
            ordered.filter { it.finished }.forEach { driver ->
                val faded = highlighted.isNotEmpty() && driver.driverId !in highlighted
                drawNumberBadge(driver, scale, textMeasurer, faded)
            }
        }
    }
}

private fun DrawScope.drawAxes(
    scale: ChartScale,
    rows: Int,
    totalLaps: Int,
    startLabel: String,
    textMeasurer: TextMeasurer,
    style: TextStyle,
    guide: Color
) {
    for (position in 1..rows) {
        val y = scale.y(position)
        drawLine(guide, Offset(scale.x(0), y), Offset(scale.x(totalLaps), y), strokeWidth = 1f)
        val label = textMeasurer.measure(position.toString(), style)
        drawText(label, topLeft = Offset(2.dp.toPx(), y - label.size.height / 2f))
    }

    val step = if (totalLaps <= 60) 5 else 10
    // The last lap is always labelled; a regular mark too close to it is skipped.
    val marks = (step..totalLaps step step).filter { totalLaps - it >= step / 2 + 1 } + totalLaps
    val top = rows * scale.rowHeight + 4.dp.toPx()
    (listOf(0) + marks).forEach { lap ->
        val label = textMeasurer.measure(if (lap == 0) startLabel else lap.toString(), style)
        drawText(label, topLeft = Offset(scale.x(lap) - label.size.width / 2f, top))
    }
}

private fun DrawScope.drawDriver(
    driver: LapChartDriver,
    scale: ChartScale,
    color: Color,
    background: Color,
    dashed: Boolean,
    emphasised: Boolean,
    faded: Boolean
) {
    val path = Path().apply {
        moveTo(scale.x(0), scale.y(driver.startPosition))
        driver.positions.forEachIndexed { index, position -> lineTo(scale.x(index + 1), scale.y(position)) }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = if (emphasised) 3.5.dp.toPx() else 2.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())) else null
        )
    )
    if (faded) return

    driver.pitLaps.forEach { lap ->
        val position = driver.positions.getOrNull(lap - 1) ?: return@forEach
        val center = Offset(scale.x(lap), scale.y(position))
        drawCircle(color, radius = 3.5.dp.toPx(), center = center)
        drawCircle(background, radius = 1.5.dp.toPx(), center = center)
    }

    if (!driver.finished) {
        val lastLap = driver.positions.size
        val end = Offset(scale.x(lastLap), scale.y(positionAt(driver, lastLap) ?: driver.startPosition))
        val arm = 3.5.dp.toPx()
        drawLine(color, end + Offset(-arm, -arm), end + Offset(arm, arm), strokeWidth = 2.dp.toPx())
        drawLine(color, end + Offset(-arm, arm), end + Offset(arm, -arm), strokeWidth = 2.dp.toPx())
    }
}

private fun DrawScope.drawNumberBadge(
    driver: LapChartDriver,
    scale: ChartScale,
    textMeasurer: TextMeasurer,
    faded: Boolean
) {
    val position = driver.positions.lastOrNull() ?: return
    val teamColor = TeamColors.forConstructor(driver.constructorId)
    val center = Offset(size.width - RightGutter.toPx() / 2f, scale.y(position))
    drawCircle(teamColor.copy(alpha = if (faded) 0.2f else 1f), radius = 8.5.dp.toPx(), center = center)
    val label = textMeasurer.measure(
        driver.number,
        TextStyle(
            fontFamily = GoogleSansFlexFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = (if (teamColor.luminance() > 0.45f) Color.Black else Color.White)
                .copy(alpha = if (faded) 0.4f else 1f)
        )
    )
    drawText(label, topLeft = center - Offset(label.size.width / 2f, label.size.height / 2f))
}
