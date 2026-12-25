package com.stint.feature.calendar.component

import com.stint.feature.calendar.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.motion.expressiveBounceClickable
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.model.GrandPrix
import com.stint.feature.calendar.util.CalendarDateUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

@Composable
fun MonthCalendarGrid(
    selectedMonth: YearMonth,
    monthRaces: List<GrandPrix>,
    onDayClicked: (GrandPrix, LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val daysInMonth = selectedMonth.lengthOfMonth()
    val firstDayOfMonth = selectedMonth.atDay(1)
    // In java.time DayOfWeek: Monday is 1, Sunday is 7.
    val startDayOffset = firstDayOfMonth.dayOfWeek.value - 1 // 0 for Monday, 6 for Sunday

    val today = remember { LocalDate.now() }

    // Map each day with F1 activity to its corresponding GrandPrix (recomputed only when inputs change)
    val f1DaysMap = remember(monthRaces, selectedMonth) {
        buildMap<LocalDate, GrandPrix> {
            for (gp in monthRaces) {
                for (date in CalendarDateUtils.getGrandPrixDates(gp)) {
                    if (YearMonth.from(date) == selectedMonth) put(date, gp)
                }
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Month Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${CalendarDateUtils.getMonthName(selectedMonth)} ${selectedMonth.year}".uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (monthRaces.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                // unslop-anything-ignore status-dot — calendar legend swatch paired with label
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(F1Red)
                        )
                        Spacer(modifier = Modifier.padding(2.dp))
                        Text(
                            text = stringResource(R.string.calendar_gp_days),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Localized single-letter weekday headers (Monday to Sunday)
            val locale = LocalConfiguration.current.locales[0]
            val weekDayHeaders = remember(locale) {
                DayOfWeek.entries.map { it.getDisplayName(TextStyle.NARROW, locale).uppercase(locale) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                weekDayHeaders.forEach { header ->
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Days Grid
            val totalCells = startDayOffset + daysInMonth
            val totalRows = (totalCells + 6) / 7

            for (row in 0 until totalRows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (col in 0..6) {
                        val cellIndex = row * 7 + col
                        val dayNumber = cellIndex - startDayOffset + 1

                        if (dayNumber in 1..daysInMonth) {
                            val date = selectedMonth.atDay(dayNumber)
                            val gp = f1DaysMap[date]
                            val isF1Day = gp != null
                            val isToday = date == today

                            val gpDayDescription = if (isF1Day && gp != null) {
                                stringResource(R.string.calendar_day_gp_description, dayNumber, gp.raceName)
                            } else null

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isF1Day -> F1Red.copy(alpha = 0.2f)
                                            isToday -> MaterialTheme.colorScheme.surfaceVariant
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isF1Day || isToday) 1.dp else 0.dp,
                                        color = when {
                                            isF1Day -> F1Red
                                            isToday -> MaterialTheme.colorScheme.outline
                                            else -> Color.Transparent
                                        },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .then(
                                    if (isF1Day && gp != null) {
                                        Modifier
                                            .semantics(mergeDescendants = true) {
                                                if (gpDayDescription != null) {
                                                    contentDescription = gpDayDescription
                                                }
                                            }
                                            .expressiveBounceClickable(enabled = true) {
                                                onDayClicked(gp, date)
                                            }
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = dayNumber.toString(),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (isF1Day || isToday) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 12.sp
                                        ),
                                        color = when {
                                            isF1Day -> F1Red
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (isF1Day) {
                                        Box(
                                            modifier = Modifier
                                                // unslop-anything-ignore status-dot — calendar event marker backed by GP day semantics
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(F1Red)
                                        )
                                    }
                                }
                            }
                        } else {
                            // Empty cell before first day or after last day
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
