package com.stint.feature.livetiming.component

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import com.stint.core.designsystem.theme.StatusColors
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.stint.feature.livetiming.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.ripple
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.motion.expressiveBounceClickable
import com.stint.core.designsystem.theme.F1Carbon
import com.stint.core.designsystem.theme.F1DarkAsphalt
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.F1GreenLive
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.SectorColor
import com.stint.core.model.SessionType

/**
 * Maps [SectorColor] to standard Formula 1 broadcast telemetry colors:
 * - PURPLE: Fastest overall in session (#9333EA)
 * - GREEN: Driver personal best (#16A34A)
 * - YELLOW: Slower / regular sector (#CA8A04)
 * - INACTIVE: Not yet set or invalid (transparent/outline)
 */
fun SectorColor.toColor(): Color = when (this) {
    SectorColor.PURPLE -> Color(0xFF9333EA)
    SectorColor.GREEN -> Color(0xFF16A34A)
    SectorColor.YELLOW -> Color(0xFFCA8A04)
    SectorColor.INACTIVE -> Color.Transparent
}

/**
 * Compact Sector Badge representing S1, S2, or S3 with official F1 sector status coloring.
 */
@Composable
fun SectorBadge(
    sectorNumber: Int,
    color: SectorColor,
    modifier: Modifier = Modifier
) {
    val isInactive = color == SectorColor.INACTIVE
    val bgColor = color.toColor()

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = towerDp(24), minHeight = 18.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (isInactive) F1DarkAsphalt else bgColor)
            .then(
                if (isInactive) {
                    Modifier.border(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(3.dp)
                    )
                } else Modifier
            )
            .padding(horizontal = 2.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "S$sectorNumber",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = GoogleSansFlexFamily,
                fontFeatureSettings = TABULAR_NUMBERS,
                fontSize = 9.sp
            ),
            color = if (isInactive) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f) else Color.White
        )
    }
}

private const val TOWER_BASE_WIDTH_DP = 380
private const val MAX_TOWER_FONT_SCALE = 1.6f

/** Font scale applied to the tower's fixed column widths (1f at the default text size). */
private val LocalTowerScale = compositionLocalOf { 1f }

@Composable
private fun towerDp(base: Int): Dp = (base * LocalTowerScale.current).dp

/**
 * TimingTower is the live split-view leaderboard component for all drivers on the grid.
 *
 * Header columns:
 * - Race: POS | PILOTO | GAP | INT | S1 | S2 | S3 | NEUMÁTICO
 * - Practice / Qualifying: POS | PILOTO | TIEMPO | GAP | S1 | S2 | S3 | NEUMÁTICO
 */
@Composable
fun TimingTower(
    drivers: List<DriverLiveTiming>,
    onDriverClicked: (DriverLiveTiming) -> Unit,
    modifier: Modifier = Modifier,
    selectedDriverNumber: Int? = null,
    sessionType: SessionType = SessionType.RACE
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            ),
        color = F1Carbon,
        tonalElevation = 3.dp
    ) {
        // The columns have fixed widths that grow with the system font scale; when the screen is
        // narrower than that (small phone, large text) the whole table scrolls horizontally
        // instead of clipping its labels.
        val fontScale = LocalDensity.current.fontScale.coerceIn(1f, MAX_TOWER_FONT_SCALE)
        CompositionLocalProvider(LocalTowerScale provides fontScale) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val contentWidth = maxOf(maxWidth, (TOWER_BASE_WIDTH_DP * fontScale).dp)
        Column(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .width(contentWidth)
                .fillMaxHeight()
                .padding(vertical = 4.dp)
        ) {
            // Header Row
            TimingTowerHeader(
                sessionType = sessionType,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                thickness = 1.dp
            )

            // Scrollable List of Drivers
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = drivers,
                    key = { _, driver -> driver.driverNumber }
                ) { index, driver ->
                    val isSelected = driver.driverNumber == selectedDriverNumber
                    DriverLeaderboardRow(
                        driver = driver,
                        sessionType = sessionType,
                        isSelected = isSelected,
                        onClick = { onDriverClicked(driver) },
                        isEven = index % 2 == 0,
                        modifier = Modifier.animateItem()
                    )
                    if (index < drivers.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f),
                            thickness = 0.5.dp
                        )
                    }
                }
            }
        }
        }
        }
    }
}

@Composable
private fun TimingTowerHeader(
    sessionType: SessionType,
    modifier: Modifier = Modifier
) {
    val isTimedSession = sessionType == SessionType.PRACTICE || sessionType == SessionType.QUALIFYING

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // POS
        Text(
            text = stringResource(R.string.livetiming_col_pos),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(towerDp(42)),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.width(towerDp(4)))

        // PILOTO
        Text(
            text = stringResource(R.string.livetiming_col_driver),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(towerDp(62)),
            textAlign = TextAlign.Start
        )

        Spacer(modifier = Modifier.weight(1f))

        if (isTimedSession) {
            // TIEMPO (Mejor vuelta)
            Text(
                text = stringResource(R.string.livetiming_col_time),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(towerDp(56)),
                textAlign = TextAlign.End
            )

            Spacer(modifier = Modifier.width(towerDp(4)))

            // GAP
            Text(
                text = "GAP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(towerDp(48)),
                textAlign = TextAlign.End
            )
        } else {
            // GAP
            Text(
                text = "GAP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(towerDp(52)),
                textAlign = TextAlign.End
            )

            Spacer(modifier = Modifier.width(towerDp(6)))

            // INT
            Text(
                text = "INT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(towerDp(48)),
                textAlign = TextAlign.End
            )
        }

        Spacer(modifier = Modifier.width(towerDp(8)))

        // S1, S2, S3
        Row(
            modifier = Modifier.width(towerDp(78)),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "S1",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(towerDp(24)),
                textAlign = TextAlign.Center
            )
            Text(
                text = "S2",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(towerDp(24)),
                textAlign = TextAlign.Center
            )
            Text(
                text = "S3",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(towerDp(24)),
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.width(towerDp(8)))

        // NEUMÁTICO
        Text(
            text = stringResource(R.string.livetiming_col_tyre),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(towerDp(52)),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DriverLeaderboardRow(
    driver: DriverLiveTiming,
    sessionType: SessionType,
    isSelected: Boolean,
    onClick: () -> Unit,
    isEven: Boolean,
    modifier: Modifier = Modifier
) {
    val isTimedSession = sessionType == SessionType.PRACTICE || sessionType == SessionType.QUALIFYING
    val teamColor = TeamColors.forConstructor(driver.constructorId)
    val rowBackground = when {
        isSelected -> teamColor.copy(alpha = 0.16f)
        isEven -> Color.Transparent
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.12f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .expressiveBounceClickable(rippleColor = teamColor, onClick = onClick)
            .background(rowBackground)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Col 1: Position & Delta
        Row(
            modifier = Modifier.width(towerDp(42)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${driver.position}",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS
                ),
                color = if (driver.position <= 3) StatusColors.Gold else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(towerDp(18)),
                textAlign = TextAlign.End
            )

            Spacer(modifier = Modifier.width(towerDp(2)))

            // Delta Icon & Number
            PositionDeltaIndicator(
                diff = driver.positionDiff,
                modifier = Modifier.width(towerDp(20))
            )
        }

        Spacer(modifier = Modifier.width(towerDp(4)))

        // Col 2: Team Strip + Driver Code + Driver Number
        Row(
            modifier = Modifier.width(towerDp(62)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 3dp Team Color Vertical Strip
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(teamColor)
            )

            Spacer(modifier = Modifier.width(towerDp(5)))

            Column {
                Text(
                    text = driver.code.ifEmpty { driver.familyName.take(3).uppercase() },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS,
                        letterSpacing = 0.5.sp,
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "#${driver.driverNumber}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS,
                        fontSize = 9.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Status or Gap / Int / Lap Time
        if (driver.isDnf || driver.isOut) {
            // DNF / OUT Status Badge
            Row(
                modifier = Modifier.width(towerDp(108)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(text = "OUT", color = F1Red)
            }
        } else if (isTimedSession) {
            val timeDisplay = driver.bestLapTime ?: if (driver.inPit) "NO TIME" else "-"
            val gapDisplay: String = if (driver.position == 1) stringResource(R.string.livetiming_leader) else (driver.gapToLeader ?: "-")

            // TIEMPO (Mejor vuelta)
            Row(
                modifier = Modifier.width(towerDp(56)),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (driver.inPit) {
                    val pitLabel = stringResource(R.string.livetiming_in_pit)
                    Text(
                        text = "P",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp
                        ),
                        color = StatusColors.Warning,
                        modifier = Modifier
                            .semantics { contentDescription = pitLabel }
                            .padding(end = 3.dp)
                    )
                }
                Text(
                    text = timeDisplay,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS,
                        fontSize = 10.sp
                    ),
                    color = if (driver.position == 1) F1GoldAccent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(towerDp(4)))

            // GAP
            Text(
                text = gapDisplay,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS,
                    fontSize = 10.sp
                ),
                color = if (driver.position == 1) F1GreenLive else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(towerDp(48)),
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            // RACE MODE: GAP & INT
            val gap = driver.gapToLeader
            val gapDisplay = when {
                driver.inPit -> "PIT"
                driver.position == 1 -> stringResource(R.string.livetiming_leader)
                gap != null -> gap
                else -> "-"
            }

            if (driver.inPit) {
                Row(
                    modifier = Modifier.width(towerDp(106)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(text = "PIT", color = StatusColors.Warning)
                }
            } else {
                Text(
                    text = gapDisplay,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS,
                        fontSize = 11.sp
                    ),
                    color = if (driver.position == 1) F1GreenLive else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(towerDp(52)),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.width(towerDp(6)))

                // Interval to Ahead
                val interval = driver.intervalToAhead
                val intDisplay = when {
                    driver.position == 1 -> "-"
                    interval != null -> interval
                    else -> "-"
                }

                Text(
                    text = intDisplay,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS,
                        fontSize = 10.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(towerDp(48)),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(towerDp(8)))

        // Sector Badges: S1, S2, S3
        Row(
            modifier = Modifier.width(towerDp(78)),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectorBadge(sectorNumber = 1, color = driver.s1Color)
            SectorBadge(sectorNumber = 2, color = driver.s2Color)
            SectorBadge(sectorNumber = 3, color = driver.s3Color)
        }

        Spacer(modifier = Modifier.width(towerDp(8)))

        // Tyre Badge
        Box(
            modifier = Modifier.width(towerDp(52)),
            contentAlignment = Alignment.Center
        ) {
            TyreBadge(
                compound = driver.tyreCompound,
                laps = driver.tyreLaps,
                compact = true
            )
        }
    }
}

/**
 * Displays green up arrow with gain count, red down arrow with loss, or neutral dash.
 */
@Composable
private fun PositionDeltaIndicator(
    diff: Int,
    modifier: Modifier = Modifier
) {
    when {
        diff > 0 -> {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowDropUp,
                    contentDescription = pluralStringResource(R.plurals.livetiming_positions_gained, diff, diff),
                    tint = StatusColors.Positive,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$diff",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = StatusColors.Positive
                )
            }
        }
        diff < 0 -> {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = pluralStringResource(R.plurals.livetiming_positions_lost, -diff, -diff),
                    tint = StatusColors.Negative,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${-diff}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = StatusColors.Negative
                )
            }
        }
        else -> {
            Box(
                modifier = modifier,
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "-",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
        }
    }
}

/**
 * Status Badge for PIT (amber) and OUT/DNF (red).
 */
@Composable
private fun StatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.2f))
            .border(width = 1.dp, color = color.copy(alpha = 0.8f), shape = RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = GoogleSansFlexFamily,
                fontFeatureSettings = TABULAR_NUMBERS,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp
            ),
            color = color
        )
    }
}
