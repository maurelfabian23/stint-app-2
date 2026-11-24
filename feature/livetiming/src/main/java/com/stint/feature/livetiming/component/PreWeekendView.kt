package com.stint.feature.livetiming.component

import androidx.compose.foundation.layout.defaultMinSize
import com.stint.core.designsystem.component.countdownSemantics
import com.stint.core.designsystem.component.spokenDescription
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.designsystem.component.rememberCountdown
import com.stint.core.designsystem.motion.RollingDigitsText
import com.stint.core.designsystem.theme.F1Carbon
import com.stint.core.designsystem.theme.F1CardBorderDark
import com.stint.core.designsystem.theme.F1DarkAsphalt
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Pre-Weekend view presented when the Grand Prix weekend has not started yet:
 * 1. Circuit Hero Card with technical track specs (length, corners, DRS zones, lap record).
 * 2. Live Countdown Timer to the opening session (FP1 / Shootout).
 * 3. Complete weekend session schedule in local time with "Próximamente" badges.
 */
@Composable
fun PreWeekendView(
    grandPrix: GrandPrix,
    nextSession: Session,
    sessionsSchedule: List<Session>,
    modifier: Modifier = Modifier,
    circuitSpecs: com.stint.core.model.CircuitSpecs? = null
) {
    val specs = remember(grandPrix.circuitId, circuitSpecs) {
        circuitSpecs ?: getCircuitTechnicalSpecs(grandPrix.circuitId)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // 1. Circuit Hero & Track Specs
        item {
            CircuitHeroCard(
                grandPrix = grandPrix,
                specs = specs
            )
        }

        // 2. Countdown to Opening Session
        item {
            OpeningSessionCountdownCard(nextSession = nextSession)
        }

        // 3. Weekend Sessions Schedule Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = F1Red,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.livetiming_weekend_schedule),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Schedule list items
        items(sessionsSchedule, key = { it.id }) { session ->
            WeekendSessionScheduleRow(
                session = session,
                isNext = session.id == nextSession.id
            )
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * Circuit Hero Card showcasing the venue, country, locality, and technical specs.
 */
@Composable
private fun CircuitHeroCard(
    grandPrix: GrandPrix,
    specs: CircuitTechnicalSpecs?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, F1CardBorderDark, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = F1Carbon)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            // Header: Round badge and Locality / Country
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(F1Red)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.livetiming_round, grandPrix.round),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        ),
                        color = Color.White
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${grandPrix.locality}, ${grandPrix.country}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Grand Prix Name
            Text(
                text = grandPrix.raceName,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Circuit Name
            Text(
                text = grandPrix.circuitName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Specs are static reference data: shown only for circuits we actually know.
            if (specs != null) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(14.dp))

                // 4 Technical Specs Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SpecItem(
                        icon = Icons.Default.LinearScale,
                        label = stringResource(R.string.livetiming_spec_length),
                        value = specs.lengthKm
                    )
                    SpecItem(
                        icon = Icons.Default.Timeline,
                        label = stringResource(R.string.livetiming_spec_turns),
                        value = "${specs.turns}"
                    )
                    SpecItem(
                        icon = Icons.Default.Speed,
                        label = stringResource(R.string.livetiming_spec_drs_zones),
                        value = "${specs.drsZones}"
                    )
                    SpecItem(
                        icon = Icons.Default.Timer,
                        label = stringResource(R.string.livetiming_spec_lap_record),
                        value = specs.lapRecord,
                        subtitle = specs.recordDriver
                    )
                }
            }
        }
    }
}

@Composable
private fun SpecItem(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = F1GoldAccent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = GoogleSansFlexFamily,
                fontFeatureSettings = TABULAR_NUMBERS
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Opening Session Countdown Card.
 */
@Composable
private fun OpeningSessionCountdownCard(
    nextSession: Session,
    modifier: Modifier = Modifier
) {
    // Read here, not in PreWeekendView: only this card recomposes every second.
    val countdown by rememberCountdown(nextSession.startTime)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, F1CardBorderDark, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = F1Carbon)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(F1Red)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.livetiming_countdown),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        ),
                        color = F1Red
                    )
                }

                Text(
                    text = nextSession.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Countdown digits row
            val spokenCountdown = countdown.spokenDescription()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .countdownSemantics(spokenCountdown),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CountdownTimeBlock(value = countdown.formattedDays, label = stringResource(R.string.livetiming_unit_days))
                CountdownDivider()
                CountdownTimeBlock(value = countdown.formattedHours, label = stringResource(R.string.livetiming_unit_hours))
                CountdownDivider()
                CountdownTimeBlock(value = countdown.formattedMinutes, label = stringResource(R.string.livetiming_unit_minutes))
                CountdownDivider()
                CountdownTimeBlock(value = countdown.formattedSeconds, label = stringResource(R.string.livetiming_unit_seconds))
            }
        }
    }
}

@Composable
private fun CountdownTimeBlock(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 62.dp, minHeight = 52.dp)
                .padding(horizontal = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(F1DarkAsphalt)
                .border(1.dp, F1CardBorderDark, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            RollingDigitsText(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS,
                    fontSize = 24.sp
                ),
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CountdownDivider() {
    Text(
        text = ":",
        style = MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.Bold
        ),
        color = F1GoldAccent,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
    )
}


/**
 * Individual session row inside the weekend schedule.
 */
@Composable
private fun WeekendSessionScheduleRow(
    session: Session,
    isNext: Boolean,
    modifier: Modifier = Modifier
) {
    val locale = LocalConfiguration.current.locales[0]
    val timeToBeConfirmed = stringResource(R.string.livetiming_time_tbc)
    val localTimeStr = remember(session.startTime, locale, timeToBeConfirmed) {
        session.startTime?.let { instant ->
            val zdt = instant.atZone(ZoneId.systemDefault())
            val dayName = zdt.format(DateTimeFormatter.ofPattern("EEEE", locale))
                .replaceFirstChar { it.titlecase(locale) }
            val time = zdt.format(DateTimeFormatter.ofPattern("HH:mm"))
            "$dayName $time"
        } ?: timeToBeConfirmed
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                1.dp,
                if (isNext) F1Red.copy(alpha = 0.6f) else F1CardBorderDark,
                RoundedCornerShape(12.dp)
            ),
        shape = RoundedCornerShape(12.dp),
        color = if (isNext) F1DarkAsphalt else F1Carbon
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = session.name,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = localTimeStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (isNext) F1Red.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                    .border(
                        1.dp,
                        if (isNext) F1Red.copy(alpha = 0.5f) else Color.Transparent,
                        RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(if (isNext) R.string.livetiming_session_next else R.string.livetiming_session_upcoming),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = if (isNext) F1Red else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Technical specification data for an F1 circuit.
 */
typealias CircuitTechnicalSpecs = com.stint.core.model.CircuitSpecs


fun getCircuitTechnicalSpecs(circuitId: String?): CircuitTechnicalSpecs? {
    val id = circuitId?.lowercase() ?: ""
    return when {
        id.contains("albert") || id.contains("melbourne") ->
            CircuitTechnicalSpecs("5.278 km", 14, 4, "1:19.813", "Ch. Leclerc", "2024")
        id.contains("bahrain") || id.contains("sakhir") ->
            CircuitTechnicalSpecs("5.412 km", 15, 3, "1:31.447", "P. de la Rosa", "2005")
        id.contains("jeddah") || id.contains("saudi") ->
            CircuitTechnicalSpecs("6.174 km", 27, 3, "1:30.734", "L. Hamilton", "2021")
        id.contains("suzuka") || id.contains("japan") ->
            CircuitTechnicalSpecs("5.807 km", 18, 1, "1:30.983", "L. Hamilton", "2019")
        id.contains("shanghai") || id.contains("china") ->
            CircuitTechnicalSpecs("5.451 km", 16, 2, "1:32.238", "M. Schumacher", "2004")
        id.contains("miami") ->
            CircuitTechnicalSpecs("5.412 km", 19, 3, "1:29.708", "M. Verstappen", "2023")
        id.contains("monaco") || id.contains("monte") ->
            CircuitTechnicalSpecs("3.337 km", 19, 1, "1:12.909", "L. Hamilton", "2021")
        id.contains("catalunya") || id.contains("barcelona") || id.contains("spain") ->
            CircuitTechnicalSpecs("4.657 km", 14, 2, "1:16.330", "M. Verstappen", "2023")
        id.contains("villeneuve") || id.contains("montreal") || id.contains("canada") ->
            CircuitTechnicalSpecs("4.361 km", 14, 2, "1:13.078", "V. Bottas", "2019")
        id.contains("red_bull") || id.contains("spielberg") || id.contains("austria") ->
            CircuitTechnicalSpecs("4.318 km", 10, 3, "1:05.619", "C. Sainz", "2020")
        id.contains("silverstone") || id.contains("britain") || id.contains("british") ->
            CircuitTechnicalSpecs("5.891 km", 18, 2, "1:27.097", "M. Verstappen", "2020")
        id.contains("hungaroring") || id.contains("hungary") || id.contains("budapest") ->
            CircuitTechnicalSpecs("4.381 km", 14, 2, "1:16.627", "L. Hamilton", "2020")
        id.contains("spa") || id.contains("francorchamps") || id.contains("belgium") ->
            CircuitTechnicalSpecs("7.004 km", 19, 2, "1:44.701", "S. Pérez", "2024")
        id.contains("zandvoort") || id.contains("dutch") || id.contains("netherlands") ->
            CircuitTechnicalSpecs("4.259 km", 14, 2, "1:11.097", "L. Hamilton", "2021")
        id.contains("monza") || id.contains("italy") || id.contains("italia") ->
            CircuitTechnicalSpecs("5.793 km", 11, 2, "1:21.046", "R. Barrichello", "2004")
        id.contains("baku") || id.contains("azerbaijan") ->
            CircuitTechnicalSpecs("6.003 km", 20, 2, "1:43.009", "C. Leclerc", "2019")
        // Must precede the Singapore branch: "yas_marina" also contains "marina".
        id.contains("yas_marina") || id.contains("abu_dhabi") ->
            CircuitTechnicalSpecs("5.281 km", 16, 2, "1:26.103", "M. Verstappen", "2021")
        id.contains("marina") || id.contains("singapore") ->
            CircuitTechnicalSpecs("4.940 km", 19, 4, "1:34.486", "D. Ricciardo", "2024")
        id.contains("americas") || id.contains("cota") || id.contains("austin") ->
            CircuitTechnicalSpecs("5.513 km", 20, 2, "1:36.169", "C. Leclerc", "2019")
        id.contains("rodriguez") || id.contains("mexico") ->
            CircuitTechnicalSpecs("4.304 km", 17, 3, "1:17.774", "V. Bottas", "2021")
        id.contains("interlagos") || id.contains("brazil") || id.contains("sao_paulo") ->
            CircuitTechnicalSpecs("4.309 km", 15, 2, "1:10.540", "V. Bottas", "2018")
        id.contains("vegas") || id.contains("las_vegas") ->
            CircuitTechnicalSpecs("6.201 km", 17, 2, "1:35.490", "O. Piastri", "2023")
        id.contains("losail") || id.contains("qatar") ->
            CircuitTechnicalSpecs("5.419 km", 16, 1, "1:24.319", "M. Verstappen", "2023")
        else -> null
    }
}
