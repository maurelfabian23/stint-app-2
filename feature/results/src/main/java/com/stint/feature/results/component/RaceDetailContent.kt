package com.stint.feature.results.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.common.util.countryFlagEmoji
import com.stint.core.designsystem.component.PositionBadge
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.designsystem.theme.StatusColors
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.designsystem.theme.TeamLogos
import com.stint.core.model.CircuitOutline
import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.feature.results.R

/** "25" for whole points, "12.5" for half points (shortened races). */
internal fun formatPoints(points: Float): String =
    if (points % 1f == 0f) points.toInt().toString() else points.toString()

/** Race detail: header, podium, fastest lap and the full classification. */
@Composable
internal fun RaceDetailContent(race: PastRace, modifier: Modifier = Modifier, circuit: CircuitOutline? = null) {
    val podium = remember(race) { race.podium }
    val fastestLap = remember(race) { race.fastestLap }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "header") { RaceHeader(race) }

        if (podium.isNotEmpty()) {
            item(key = "podium") {
                Column(modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)) {
                    SectionLabel(stringResource(R.string.results_podium))
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        podium.forEach { PodiumCard(result = it, modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }

        if (fastestLap?.fastestLapTime != null) {
            item(key = "fastest_lap") {
                FastestLapBanner(fastestLap = fastestLap, modifier = Modifier.padding(bottom = 8.dp))
            }
        }

        item(key = "classification_header") {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel(stringResource(R.string.results_race_classification, race.results.size))
                    SectionLabel(stringResource(R.string.results_points_header))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
            }
        }

        items(race.results, key = { "${it.driverId}_${it.permanentNumber}_${it.driverCode}" }) { result ->
            RaceResultRow(result = result)
        }

        if (circuit != null) {
            item(key = "circuit") {
                CircuitCard(race, circuit, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            fontSize = 11.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun RaceHeader(race: PastRace) {
    val date = remember(race.date) { formatRaceDate(race.date) }

    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = countryFlagEmoji(race.country), style = MaterialTheme.typography.headlineSmall)
            RoundBadge(race.round)
            Text(
                text = date,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = listOf(race.circuitName, race.locality, race.country)
                    .filter { it.isNotBlank() }
                    .joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PodiumCard(
    result: PastRaceResult,
    modifier: Modifier = Modifier
) {
    val teamColor = TeamColors.forConstructor(result.constructorId)
    val logoRes = TeamLogos.forConstructor(result.constructorId)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(
                width = 1.dp,
                color = if (result.position == 1) F1GoldAccent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Position badge (shared design-system component)
            PositionBadge(position = result.position)

            Spacer(modifier = Modifier.height(8.dp))

            // Team Logo
            Image(
                painter = painterResource(logoRes),
                contentDescription = result.constructorName,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Driver Code & Number
            Text(
                text = result.driverCode,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )

            Text(
                text = result.familyName,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Time / Gap
            Text(
                text = result.time ?: (if (result.position == 1) stringResource(R.string.results_winner) else "+--"),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS,
                    fontWeight = FontWeight.Bold
                ),
                color = teamColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FastestLapBanner(
    fastestLap: PastRaceResult,
    modifier: Modifier = Modifier
) {
    val purpleColor = StatusColors.FastestLap

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(purpleColor.copy(alpha = 0.12f))
            .border(1.dp, purpleColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = purpleColor
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = stringResource(R.string.results_fastest_lap_caps),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = purpleColor
                    )
                    Text(
                        text = "${fastestLap.fullName} (${fastestLap.driverCode})",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = fastestLap.fastestLapTime ?: "---",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS,
                    fontSize = 14.sp
                ),
                color = purpleColor
            )
        }
    }
}

@Composable
private fun RaceResultRow(
    result: PastRaceResult,
    modifier: Modifier = Modifier
) {
    val teamColor = TeamColors.forConstructor(result.constructorId)
    val logoRes = TeamLogos.forConstructor(result.constructorId)
    val positionsGained = result.positionsGained
    val isFastestLap = result.fastestLapRank == 1

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Position + Delta + Team Color Strip + Driver & Team Info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Position badge
                PositionBadge(position = result.position)

                Spacer(modifier = Modifier.width(6.dp))

                // Delta from Grid
                DeltaIndicator(positionsGained = positionsGained)

                Spacer(modifier = Modifier.width(8.dp))

                // Team color vertical strip
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(teamColor)
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Team Crest/Logo
                Image(
                    painter = painterResource(logoRes),
                    contentDescription = result.constructorName,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Fit
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Driver details
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = result.driverCode,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "#${result.permanentNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isFastestLap) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = stringResource(R.string.results_fastest_lap),
                                modifier = Modifier.size(12.dp),
                                tint = StatusColors.FastestLap
                            )
                        }
                    }

                    Text(
                        text = result.fullName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right: Time / Status + Points
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    val timeOrStatus = when {
                        result.position == 1 -> result.time ?: stringResource(R.string.results_winner)
                        result.status == "Finished" || result.status.startsWith("+") -> result.time ?: result.status
                        else -> result.status
                    }

                    Text(
                        text = timeOrStatus,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS,
                            fontSize = 11.sp
                        ),
                        color = when {
                            result.position == 1 -> F1GoldAccent
                            result.status != "Finished" && !result.status.startsWith("+") -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )

                    if (result.points > 0f) {
                        Text(
                            text = stringResource(R.string.results_points_gained, formatPoints(result.points)),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = GoogleSansFlexFamily,
                                fontFeatureSettings = TABULAR_NUMBERS,
                                fontSize = 11.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DeltaIndicator(
    positionsGained: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.defaultMinSize(minWidth = 28.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        when {
            positionsGained > 0 -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropUp,
                        contentDescription = stringResource(R.string.results_positions_gained),
                        modifier = Modifier.size(14.dp),
                        tint = StatusColors.Positive
                    )
                    Text(
                        text = "$positionsGained",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = StatusColors.Positive
                    )
                }
            }
            positionsGained < 0 -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = stringResource(R.string.results_positions_lost),
                        modifier = Modifier.size(14.dp),
                        tint = StatusColors.Negative
                    )
                    Text(
                        text = "${kotlin.math.abs(positionsGained)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = StatusColors.Negative
                    )
                }
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = stringResource(R.string.results_no_change),
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
