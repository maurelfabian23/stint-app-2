package com.stint.feature.livetiming.component

import com.stint.core.designsystem.theme.StatusColors
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.stint.feature.livetiming.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.theme.F1Carbon
import com.stint.core.designsystem.theme.F1CardBorderDark
import com.stint.core.designsystem.theme.F1DarkAsphalt
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.GrandPrix
import com.stint.core.model.RaceResult

/**
 * Post-Weekend view displayed after the Sunday Grand Prix has concluded:
 * 1. Official Podium display (P1 Winner in center elevated, P2 & P3 on sides) with official team colors.
 * 2. Fastest Lap bonus award card.
 * 3. Complete classification table with official times, gaps, DNFs, and championship points.
 */
@Composable
fun PostWeekendView(
    grandPrix: GrandPrix,
    podium: List<RaceResult>,
    fullResults: List<RaceResult>,
    fastestLap: RaceResult?,
    modifier: Modifier = Modifier
) {
    val winner = podium.firstOrNull { it.position == 1 } ?: fullResults.firstOrNull { it.position == 1 }
    val p2 = podium.firstOrNull { it.position == 2 } ?: fullResults.firstOrNull { it.position == 2 }
    val p3 = podium.firstOrNull { it.position == 3 } ?: fullResults.firstOrNull { it.position == 3 }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Header: GP Name & Status
        item {
            GrandPrixConcludedHeader(grandPrix = grandPrix)
        }

        // 1. Official Podium (P2, P1, P3)
        if (winner != null) {
            item {
                OfficialPodiumCard(
                    winner = winner,
                    p2 = p2,
                    p3 = p3
                )
            }
        }

        // 2. Fastest Lap Card
        if (fastestLap != null && !fastestLap.fastestLapTime.isNullOrBlank()) {
            item {
                FastestLapCard(fastestLap = fastestLap)
            }
        }

        // 3. Full Classification Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.livetiming_final_classification),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = pluralStringResource(R.plurals.livetiming_drivers_count, fullResults.size, fullResults.size),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Table Column Headers
        item {
            PostWeekendTableHeader()
        }

        // Results Rows
        items(fullResults, key = { it.driverId.ifBlank { "pos_${it.position}" } }) { result ->
            val isFastestLapDriver = fastestLap != null && result.driverId == fastestLap.driverId
            PostWeekendResultRowItem(
                result = result,
                isFastestLapDriver = isFastestLapDriver
            )
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun GrandPrixConcludedHeader(
    grandPrix: GrandPrix,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, F1CardBorderDark, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = F1Carbon)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(StatusColors.Positive.copy(alpha = 0.2f))
                        .border(1.dp, StatusColors.Positive.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.livetiming_race_finished),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp
                        ),
                        color = StatusColors.Positive
                    )
                }

                Text(
                    text = "${grandPrix.circuitName} • ${grandPrix.country}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = grandPrix.raceName,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * 3-Tier Podium Card with P1 elevated in center, P2 on left, P3 on right.
 */
@Composable
private fun OfficialPodiumCard(
    winner: RaceResult,
    p2: RaceResult?,
    p3: RaceResult?,
    modifier: Modifier = Modifier
) {
    val winnerTeamColor = TeamColors.forConstructor(winner.constructorId)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, winnerTeamColor.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = F1Carbon)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.livetiming_official_podium),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    ),
                    color = F1GoldAccent
                )
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = F1GoldAccent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3 Podium steps: P2 (left), P1 (center, taller), P3 (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                // P2
                if (p2 != null) {
                    PodiumStep(
                        result = p2,
                        position = 2,
                        stepHeight = 100.dp,
                        accentColor = StatusColors.Silver,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.width(8.dp))

                // P1
                PodiumStep(
                    result = winner,
                    position = 1,
                    stepHeight = 135.dp,
                    accentColor = F1GoldAccent,
                    isWinner = true,
                    modifier = Modifier.weight(1.15f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                // P3
                if (p3 != null) {
                    PodiumStep(
                        result = p3,
                        position = 3,
                        stepHeight = 85.dp,
                        accentColor = StatusColors.Bronze,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PodiumStep(
    result: RaceResult,
    position: Int,
    stepHeight: androidx.compose.ui.unit.Dp,
    accentColor: Color,
    modifier: Modifier = Modifier,
    isWinner: Boolean = false
) {
    val teamColor = TeamColors.forConstructor(result.constructorId)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Driver info above the step
        Text(
            text = result.code,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.ExtraBold
            ),
            color = Color.White
        )
        Text(
            text = result.familyName,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = result.constructorName,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            color = teamColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Podium Block
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(stepHeight)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .border(
                    width = 1.dp,
                    color = accentColor.copy(alpha = if (isWinner) 0.8f else 0.4f),
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                ),
            color = F1DarkAsphalt
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "P$position",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS,
                        fontSize = if (isWinner) 28.sp else 22.sp
                    ),
                    color = accentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.livetiming_points_gained, result.points.toInt()),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp
                    ),
                    color = Color.White
                )
            }
        }
    }
}

/**
 * Fastest Lap Award Banner.
 */
@Composable
private fun FastestLapCard(
    fastestLap: RaceResult,
    modifier: Modifier = Modifier
) {
    val purpleFastest = Color(0xFF9333EA)
    val teamColor = TeamColors.forConstructor(fastestLap.constructorId)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, purpleFastest.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = F1Carbon)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            purpleFastest.copy(alpha = 0.2f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(purpleFastest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(
                            text = stringResource(R.string.livetiming_fastest_lap_point),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            ),
                            color = purpleFastest
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${fastestLap.fullName} (${fastestLap.code})",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = fastestLap.constructorName,
                            style = MaterialTheme.typography.labelSmall,
                            color = teamColor
                        )
                    }
                }

                Text(
                    text = fastestLap.fastestLapTime ?: "-",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = purpleFastest
                )
            }
        }
    }
}

@Composable
private fun PostWeekendTableHeader() {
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
                modifier = Modifier.weight(1.3f)
            )
            Text(
                text = stringResource(R.string.livetiming_col_time_status),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.2f),
                textAlign = TextAlign.End
            )
            Text(
                text = stringResource(R.string.livetiming_col_points),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(42.dp),
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun PostWeekendResultRowItem(
    result: RaceResult,
    isFastestLapDriver: Boolean
) {
    val teamColor = TeamColors.forConstructor(result.constructorId)
    val isDnf = !result.status.equals("Finished", ignoreCase = true) &&
            !result.status.startsWith("+")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(
                1.dp,
                if (result.position == 1) F1GoldAccent.copy(alpha = 0.4f) else F1CardBorderDark,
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
                        when (result.position) {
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
                    text = result.positionText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = if (result.position in 1..3) Color.Black else MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Team color vertical strip
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 22.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(teamColor)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Driver Name & Constructor
            Column(modifier = Modifier.weight(1.3f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = result.code.ifBlank { result.familyName.take(3).uppercase() },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "#${result.number}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isFastestLapDriver) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF9333EA))
                        )
                    }
                }
                Text(
                    text = result.constructorName,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = teamColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Time / Gap / Status
            Column(
                modifier = Modifier.weight(1.2f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (isDnf) result.status else (result.time ?: result.status),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = if (isDnf) MaterialTheme.colorScheme.error else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Points
            Box(
                modifier = Modifier.width(42.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (result.points > 0f) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(F1Red.copy(alpha = 0.15f))
                            .border(1.dp, F1Red.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${result.points.toInt()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                fontFamily = GoogleSansFlexFamily,
                                fontFeatureSettings = TABULAR_NUMBERS
                            ),
                            color = F1Red
                        )
                    }
                } else {
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS,
                            fontWeight = FontWeight.Normal
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
