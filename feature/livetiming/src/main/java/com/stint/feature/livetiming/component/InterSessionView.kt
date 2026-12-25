package com.stint.feature.livetiming.component

import com.stint.core.designsystem.component.displayShortName
import com.stint.core.designsystem.component.displayName
import com.stint.core.designsystem.component.countdownSemantics
import com.stint.core.designsystem.component.spokenDescription
import com.stint.core.designsystem.theme.StatusColors
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import androidx.compose.ui.res.stringResource
import com.stint.core.model.DataError
import com.stint.feature.livetiming.R
import com.stint.feature.livetiming.liveMessage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.designsystem.component.rememberCountdown
import com.stint.core.designsystem.motion.RollingDigitsText
import com.stint.core.designsystem.motion.expressiveBounceClickable
import com.stint.core.designsystem.theme.F1Carbon
import com.stint.core.designsystem.theme.F1CardBorderDark
import com.stint.core.designsystem.theme.F1DarkAsphalt
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow

/**
 * Inter-Session view displayed between track sessions during an active Grand Prix weekend:
 * 1. Next session countdown banner (e.g. "Próxima sesión: Clasificación en 2h 15m").
 * 2. Session selector chips for all completed sessions ([FP1], [FP2], [FP3], [Qualy], [Sprint]).
 * 3. Highlighted P1 session winner card.
 * 4. Full classification table (P1-P22) for the selected completed session.
 */
@Composable
fun InterSessionView(
    grandPrix: GrandPrix,
    nextSession: Session?,
    completedSessions: List<Session>,
    selectedSessionResults: List<SessionResultRow>,
    selectedSessionId: String,
    onSelectSession: (String) -> Unit,
    isLoadingResults: Boolean = false,
    resultsError: DataError? = null,
    onRetryResults: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // 1. Next Session Countdown Banner
        item {
            NextSessionBanner(nextSession = nextSession)
        }

        // 2. Session Selector Filter Chips
        if (completedSessions.isNotEmpty()) {
            item {
                CompletedSessionsSelectorRow(
                    completedSessions = completedSessions,
                    selectedSessionId = selectedSessionId,
                    onSelectSession = onSelectSession
                )
            }
        }

        // 3. Highlight P1 Winner of the selected session
        val p1Winner = selectedSessionResults.firstOrNull { it.position == 1 }
        if (p1Winner != null && !isLoadingResults) {
            item {
                SessionWinnerCard(winner = p1Winner)
            }
        }

        // 4. Session Results Classification Table
        item {
            ClassificationHeader(sessionName = completedSessions.find { it.id == selectedSessionId }?.displayName() ?: stringResource(R.string.livetiming_results_fallback))
        }

        if (isLoadingResults) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = F1Red,
                            modifier = Modifier.size(36.dp),
                            strokeWidth = 3.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.livetiming_loading_results),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (selectedSessionResults.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when {
                            resultsError != null -> resultsError.liveMessage(
                                fallbackRes = R.string.livetiming_results_error
                            )
                            else -> stringResource(R.string.livetiming_results_empty)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (resultsError != null && onRetryResults != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onRetryResults,
                            colors = ButtonDefaults.buttonColors(containerColor = F1Red)
                        ) {
                            Text(stringResource(com.stint.core.designsystem.R.string.action_retry))
                        }
                    }
                }
            }
        } else {
            // Table Column Headers
            item {
                ClassificationTableHeader()
            }

            // Results Rows
            items(selectedSessionResults, key = { "${it.driverNumber}_${it.code}" }) { row ->
                SessionResultRowItem(row = row)
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * Next session banner with countdown.
 */
@Composable
private fun NextSessionBanner(
    nextSession: Session?,
    modifier: Modifier = Modifier
) {
    // Read here, not in InterSessionView: only this banner recomposes every second.
    val countdown by rememberCountdown(nextSession?.startTime)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, F1CardBorderDark, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = F1Carbon)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = F1Red,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.livetiming_next_session),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = F1Red
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = nextSession?.displayName() ?: stringResource(R.string.livetiming_grand_prix_over),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (nextSession != null && !countdown.isFinished) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = F1DarkAsphalt,
                    border = androidx.compose.foundation.BorderStroke(1.dp, F1CardBorderDark)
                ) {
                    val spokenCountdown = countdown.spokenDescription()
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .countdownSemantics(spokenCountdown),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = F1GoldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        RollingDigitsText(
                            text = if (countdown.days > 0) {
                                "${countdown.days}d ${countdown.formattedHours}h ${countdown.formattedMinutes}m"
                            } else {
                                "${countdown.formattedHours}h ${countdown.formattedMinutes}m ${countdown.formattedSeconds}s"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = GoogleSansFlexFamily,
                                fontFeatureSettings = TABULAR_NUMBERS
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * Filter chips for switching between completed sessions.
 */
@Composable
private fun CompletedSessionsSelectorRow(
    completedSessions: List<Session>,
    selectedSessionId: String,
    onSelectSession: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        completedSessions.forEach { session ->
            val isSelected = session.id == selectedSessionId
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .expressiveBounceClickable { onSelectSession(session.id) }
                    .semantics {
                        selected = isSelected
                        role = Role.Tab
                    }
                    .background(if (isSelected) F1Red else F1Carbon)
                    .border(
                        1.dp,
                        if (isSelected) F1Red else F1CardBorderDark,
                        RoundedCornerShape(10.dp)
                    )
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = session.displayShortName(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                    ),
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Highlight P1 Winner Card.
 */
@Composable
private fun SessionWinnerCard(
    winner: SessionResultRow,
    modifier: Modifier = Modifier
) {
    val teamColor = TeamColors.forConstructor(winner.constructorId)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, teamColor.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = F1Carbon)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            teamColor.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(F1GoldAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.livetiming_session_leader),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = F1GoldAccent
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${winner.driverName} #${winner.driverNumber}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = winner.constructorName,
                            style = MaterialTheme.typography.bodySmall,
                            color = teamColor
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = winner.bestLapTime ?: displayTimeOrGap(winner.timeOrGap),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassificationHeader(sessionName: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.livetiming_classification_header, sessionName).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ClassificationTableHeader() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp)),
        color = F1DarkAsphalt
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.livetiming_col_pos),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(36.dp)
            )
            Text(
                text = stringResource(R.string.livetiming_col_driver),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.4f)
            )
            Text(
                text = stringResource(R.string.livetiming_col_time_gap),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.1f),
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun SessionResultRowItem(row: SessionResultRow) {
    val teamColor = TeamColors.forConstructor(row.constructorId)
    val isP1 = row.position == 1

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(
                1.dp,
                if (isP1) F1GoldAccent.copy(alpha = 0.4f) else F1CardBorderDark,
                RoundedCornerShape(10.dp)
            ),
        shape = RoundedCornerShape(10.dp),
        color = F1Carbon
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Position
            Box(
                modifier = Modifier
                    .width(30.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        when (row.position) {
                            1 -> F1GoldAccent
                            2 -> StatusColors.Silver
                            3 -> StatusColors.Bronze
                            else -> Color.Transparent
                        }
                    )
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${row.position}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = if (row.position <= 3) Color.Black else MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Team color vertical pill
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 22.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(teamColor)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Driver Name & Constructor
            Column(modifier = Modifier.weight(1.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.code,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "#${row.driverNumber}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = row.constructorName,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = teamColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Time / Gap & Best Lap
            Column(
                modifier = Modifier.weight(1.1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = displayTimeOrGap(row.timeOrGap),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = if (isP1) F1GoldAccent else Color.White
                )
                val bestLap = row.bestLapTime
                if (bestLap != null && bestLap != row.timeOrGap) {
                    Text(
                        text = bestLap,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Replaces the data layer's "no valid lap" marker with localized text. */
@Composable
private fun displayTimeOrGap(value: String): String =
    if (value == SessionResultRow.NO_TIME) stringResource(R.string.livetiming_no_time) else value
