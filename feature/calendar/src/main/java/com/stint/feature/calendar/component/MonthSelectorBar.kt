package com.stint.feature.calendar.component

import androidx.compose.animation.animateColorAsState
import com.stint.core.designsystem.motion.MotionTokens
import com.stint.core.designsystem.motion.expressiveBounceClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.model.GrandPrix
import com.stint.feature.calendar.util.CalendarDateUtils
import java.time.YearMonth

@Composable
fun MonthSelectorBar(
    availableMonths: List<YearMonth>,
    selectedMonth: YearMonth,
    allRaces: List<GrandPrix>,
    onMonthSelected: (YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(selectedMonth, availableMonths) {
        val index = availableMonths.indexOf(selectedMonth)
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }

    // One pass over the calendar instead of one per visible chip on every recomposition.
    val gpCounts = remember(allRaces, availableMonths) {
        availableMonths.associateWith { month -> allRaces.count { CalendarDateUtils.isGrandPrixInMonth(it, month) } }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(availableMonths, key = { it.toString() }) { month ->
            val isSelected = month == selectedMonth
            val gpCount = gpCounts[month] ?: 0

            val bgColor by animateColorAsState(
                targetValue = if (isSelected) F1Red else MaterialTheme.colorScheme.surface,
                animationSpec = MotionTokens.snappySpring(),
                label = "monthBgColor"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                animationSpec = MotionTokens.snappySpring(),
                label = "monthTextColor"
            )
            val badgeBgColor by animateColorAsState(
                targetValue = if (isSelected) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
                animationSpec = MotionTokens.snappySpring(),
                label = "badgeBgColor"
            )
            val badgeTextColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = MotionTokens.snappySpring(),
                label = "badgeTextColor"
            )

            Box(
                modifier = Modifier
                    .expressiveBounceClickable { onMonthSelected(month) }
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) F1Red else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = CalendarDateUtils.getMonthName(month).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            fontSize = 12.sp
                        ),
                        color = textColor
                    )

                    if (gpCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeBgColor)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$gpCount ${if (gpCount == 1) "GP" else "GPs"}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = badgeTextColor
                            )
                        }
                    }
                }
            }
        }
    }
}
