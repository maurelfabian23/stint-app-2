package com.stint.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.designsystem.theme.SectorColors
import com.stint.core.designsystem.theme.TrackColors
import com.stint.core.model.CircuitOutline
import com.stint.core.model.CircuitPoint
import kotlin.math.hypot

/** Places an outline inside a canvas, centred and keeping its proportions. */
class OutlineFit(outline: CircuitOutline, size: Size, padding: Float) {
    private val scale = minOf(
        (size.width - 2 * padding).coerceAtLeast(1f) / outline.width.coerceAtLeast(1f),
        (size.height - 2 * padding).coerceAtLeast(1f) / outline.height.coerceAtLeast(1f)
    )
    private val offset = Offset(
        (size.width - outline.width * scale) / 2f,
        (size.height - outline.height * scale) / 2f
    )

    fun toOffset(point: CircuitPoint): Offset = Offset(point.x * scale + offset.x, point.y * scale + offset.y)
}

/** Smooth (Catmull-Rom) segment from `points[index]` to the next point of the closed loop. */
private fun Path.curveToNext(points: List<Offset>, index: Int) {
    val n = points.size
    val p0 = points[(index - 1 + n) % n]
    val p1 = points[index % n]
    val p2 = points[(index + 1) % n]
    val p3 = points[(index + 2) % n]
    cubicTo(
        p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
        p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
        p2.x, p2.y
    )
}

/** Smooth path from point [from] to point [to] (exclusive of wrap-around beyond the loop). */
private fun curve(points: List<Offset>, from: Int, to: Int): Path = Path().apply {
    moveTo(points[from % points.size].x, points[from % points.size].y)
    for (index in from until to) curveToNext(points, index)
}

private fun unitNormal(points: List<Offset>, index: Int): Pair<Offset, Offset> {
    val n = points.size
    val before = points[(index - 2 + n) % n]
    val after = points[(index + 2) % n]
    val length = hypot(after.x - before.x, after.y - before.y).coerceAtLeast(0.001f)
    val tangent = Offset((after.x - before.x) / length, (after.y - before.y) / length)
    return tangent to Offset(-tangent.y, tangent.x)
}

private fun DrawScope.drawCrossLine(points: List<Offset>, index: Int, color: Color, width: Float) {
    val normal = unitNormal(points, index).second
    val half = 10.dp.toPx()
    val centre = points[index]
    drawLine(color, centre - normal * half, centre + normal * half, strokeWidth = width, cap = StrokeCap.Square)
}

/**
 * The track itself: bed, surface, a line coloured by sector, the start/finish line, where sectors 2
 * and 3 begin and the direction of travel. [points] are [outline]'s points already on the canvas.
 */
fun DrawScope.drawCircuitTrack(outline: CircuitOutline, points: List<Offset>, textMeasurer: TextMeasurer) {
    val n = points.size
    if (n < 8) return

    val loop = curve(points, 0, n).apply { close() }
    drawPath(loop, TrackColors.Bed, style = Stroke(18.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(loop, TrackColors.Surface, style = Stroke(11.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

    val line = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val sectors = outline.sectorStarts
    if (sectors.size == 3) {
        drawPath(curve(points, sectors[0], sectors[1]), SectorColors.S1, style = line)
        drawPath(curve(points, sectors[1], sectors[2]), SectorColors.S2, style = line)
        drawPath(curve(points, sectors[2], n), SectorColors.S3, style = line)
        listOf("S2" to SectorColors.S2, "S3" to SectorColors.S3).forEachIndexed { i, (label, color) ->
            val index = sectors[i + 1] % n
            drawCrossLine(points, index, color, 2.5.dp.toPx())
            val text = textMeasurer.measure(
                label,
                TextStyle(fontFamily = GoogleSansFlexFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = color)
            )
            val anchor = points[index] + unitNormal(points, index).second * 18.dp.toPx()
            drawText(text, topLeft = anchor - Offset(text.size.width / 2f, text.size.height / 2f))
        }
    } else {
        drawPath(loop, Color.White, style = line)
    }

    drawCrossLine(points, 0, Color.White, 4.dp.toPx())

    // Chevron a little after the start line, pointing the way the cars go.
    val at = n / 40
    val (tangent, normal) = unitNormal(points, at)
    val side = normal * 15.dp.toPx()
    val tip = points[at] - side + tangent * 4.dp.toPx()
    val back = tangent * 7.dp.toPx()
    val spread = normal * 5.dp.toPx()
    drawLine(Color.White, tip - back + spread, tip, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(Color.White, tip - back - spread, tip, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}

/** Static map of a circuit. Its height follows the outline's proportions (within sensible limits). */
@Composable
fun CircuitMap(outline: CircuitOutline, contentDescription: String, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio((outline.width / outline.height.coerceAtLeast(1f)).coerceIn(0.85f, 2f))
            .semantics { this.contentDescription = contentDescription }
    ) {
        val fit = OutlineFit(outline, size, 22.dp.toPx())
        drawCircuitTrack(outline, outline.points.map(fit::toOffset), textMeasurer)
    }
}
