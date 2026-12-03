package com.stint.feature.results.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stint.core.designsystem.component.PositionBadge
import com.stint.core.designsystem.component.displayName
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.feature.results.R
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** A numeric column to the right of the driver. */
private class ResultColumn(
    val title: String,
    val width: Dp,
    val value: (SessionResultRow) -> String
)

private val PRACTICE_IDS = setOf("fp1", "fp2", "fp3")
private const val NO_VALUE = "—"

/** The columns each kind of session has real data for. */
@Composable
private fun columnsFor(session: Session, rows: List<SessionResultRow>): List<ResultColumn> {
    val noTime = stringResource(R.string.results_no_time)
    fun shown(value: String) = if (value == SessionResultRow.NO_TIME) noTime else value
    val time = stringResource(R.string.results_col_time)
    val gap = stringResource(R.string.results_col_gap)

    return when {
        session.id in PRACTICE_IDS -> listOf(
            ResultColumn(stringResource(R.string.results_col_laps), 34.dp) {
                if (it.laps > 0) it.laps.toString() else NO_VALUE
            },
            ResultColumn(stringResource(R.string.results_col_best), 66.dp) { it.bestLapTime ?: NO_VALUE },
            // P1's "gap" is its own lap time, already shown in the previous column.
            ResultColumn(gap, 66.dp) { if (it.position == 1) NO_VALUE else shown(it.timeOrGap) }
        )
        rows.any { it.q1 != null || it.q2 != null || it.q3 != null } -> {
            val prefix = if (session.id == "sq") "SQ" else "Q"
            listOf(
                ResultColumn("${prefix}1", 64.dp) { it.q1 ?: NO_VALUE },
                ResultColumn("${prefix}2", 64.dp) { it.q2 ?: NO_VALUE },
                ResultColumn("${prefix}3", 64.dp) { it.q3 ?: NO_VALUE }
            )
        }
        session.id == "sprint" -> listOf(
            ResultColumn(time, 92.dp) { shown(it.timeOrGap) },
            ResultColumn(stringResource(R.string.results_points_header), 34.dp) { row ->
                row.points?.let(::formatPoints) ?: NO_VALUE
            }
        )
        else -> listOf(ResultColumn(time, 92.dp) { shown(it.timeOrGap) })
    }
}

/** Classification of a practice, qualifying or sprint session. */
@Composable
internal fun SessionResultsTable(
    session: Session,
    rows: List<SessionResultRow>,
    modifier: Modifier = Modifier
) {
    val columns = columnsFor(session, rows)
    val startsAt = remember(session.startTime) {
        session.startTime?.atZone(ZoneId.systemDefault())
            ?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "session_header") {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Text(
                    text = session.displayName(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (startsAt != null) {
                    Text(
                        text = startsAt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "column_titles") {
            Row(modifier = Modifier.padding(horizontal = 8.dp)) {
                HeaderText(stringResource(R.string.results_col_position), Modifier.width(40.dp))
                HeaderText(stringResource(R.string.results_col_driver), Modifier.weight(1f))
                columns.forEach { HeaderText(it.title, Modifier.width(it.width), TextAlign.End) }
            }
        }

        items(rows, key = { "${it.driverNumber}_${it.code}" }) { row ->
            SessionRow(row, columns, Modifier.animateItem())
        }
    }
}

@Composable
private fun HeaderText(text: String, modifier: Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        modifier = modifier,
        textAlign = align,
        maxLines = 1,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SessionRow(row: SessionResultRow, columns: List<ResultColumn>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(32.dp)) { PositionBadge(position = row.position) }
        TeamStrip(TeamColors.forConstructor(row.constructorId))
        DriverName(row)
        columns.forEach { column ->
            Text(
                text = column.value(row),
                modifier = Modifier.width(column.width),
                textAlign = TextAlign.End,
                maxLines = 1,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS
                )
            )
        }
    }
}

@Composable
private fun TeamStrip(color: Color) {
    Box(
        modifier = Modifier
            .width(3.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
    Spacer(modifier = Modifier.width(5.dp))
}

@Composable
private fun RowScope.DriverName(row: SessionResultRow) {
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = row.code,
            maxLines = 1,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = row.constructorName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
