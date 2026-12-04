package com.stint.feature.results.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.common.util.countryFlagEmoji
import com.stint.core.designsystem.component.StintCard
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.designsystem.theme.StatusColors
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.RaceWeekendSummary
import com.stint.feature.results.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The race date in the device's locale; the raw value if the API sent something unexpected. */
internal fun formatRaceDate(isoDate: String): String =
    runCatching { LocalDate.parse(isoDate).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }
        .getOrDefault(isoDate)

@Composable
internal fun RoundBadge(round: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(F1Red)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = stringResource(R.string.results_round, round),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
            color = Color.White
        )
    }
}

@Composable
internal fun WeekendCard(
    weekend: RaceWeekendSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val grandPrix = weekend.grandPrix
    val date = remember(grandPrix.raceDate) { formatRaceDate(grandPrix.raceDate) }

    StintCard(modifier = modifier, onClick = onClick, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = countryFlagEmoji(grandPrix.country),
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoundBadge(weekend.round)
                    Text(
                        text = date,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (weekend.isSprintWeekend) {
                        Text(
                            text = stringResource(R.string.results_sprint),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = StatusColors.Warning
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = grandPrix.raceName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                WinnerLine(weekend)
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WinnerLine(weekend: RaceWeekendSummary) {
    val winner = weekend.winner
    if (winner == null) {
        Text(
            text = stringResource(R.string.results_pending),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.EmojiEvents,
            contentDescription = stringResource(R.string.results_winner),
            modifier = Modifier.size(14.dp),
            tint = StatusColors.Gold
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = winner.fullName,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = winner.constructorName,
            style = MaterialTheme.typography.bodySmall,
            color = TeamColors.forConstructor(winner.constructorId),
            maxLines = 1
        )
    }
}
