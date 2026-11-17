package com.stint.feature.livetiming.component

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.common.timer.CountdownEngine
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
import java.util.Locale

/**
 * Pre-Weekend view presented when the Grand Prix weekend has not started yet:
 * 1. Circuit Hero Card with technical track specs (length, corners, DRS zones, lap record).
 * 2. Live Countdown Timer to the opening session (FP1 / Shootout).
 * 3. Complete weekend session schedule in local time with "Próximamente" badges.
 * 4. Pirelli Tyre compound allocation card.
 */
@Composable
fun PreWeekendView(
    grandPrix: GrandPrix,
    nextSession: Session,
    sessionsSchedule: List<Session>,
    tyreCompounds: List<String>,
    modifier: Modifier = Modifier,
    circuitSpecs: com.stint.core.model.CircuitSpecs? = null
) {
    val countdownFlow = remember(nextSession.startTime) {
        CountdownEngine.createCountdownFlow(nextSession.startTime)
    }
    val countdown by countdownFlow.collectAsState(
        initial = CountdownDisplayData(0, 0, 0, 0, isFinished = false)
    )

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
            OpeningSessionCountdownCard(
                nextSession = nextSession,
                countdown = countdown
            )
        }

        // 3. Pirelli Tyre Compounds Allocation Card
        item {
            PirelliTyreAllocationCard(tyreCompounds = tyreCompounds)
        }

        // 4. Weekend Sessions Schedule Header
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
                    text = "CRONOGRAMA DEL FIN DE SEMANA",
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
    specs: CircuitTechnicalSpecs,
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
                        text = "RONDA ${grandPrix.round}",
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
                    label = "LONGITUD",
                    value = specs.lengthKm
                )
                SpecItem(
                    icon = Icons.Default.Timeline,
                    label = "CURVAS",
                    value = "${specs.turns}"
                )
                SpecItem(
                    icon = Icons.Default.Speed,
                    label = "ZONAS DRS",
                    value = "${specs.drsZones}"
                )
                SpecItem(
                    icon = Icons.Default.Timer,
                    label = "RÉCORD VUELTA",
                    value = specs.lapRecord,
                    subtitle = specs.recordDriver
                )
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
                    fontSize = 9.sp,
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
                fontFamily = FontFamily.Monospace
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp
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
    countdown: CountdownDisplayData,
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
                        text = "CUENTA REGRESIVA",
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CountdownTimeBlock(value = countdown.formattedDays, label = "DÍAS")
                CountdownDivider()
                CountdownTimeBlock(value = countdown.formattedHours, label = "HORAS")
                CountdownDivider()
                CountdownTimeBlock(value = countdown.formattedMinutes, label = "MINS")
                CountdownDivider()
                CountdownTimeBlock(value = countdown.formattedSeconds, label = "SEGS")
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
                .size(width = 62.dp, height = 52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(F1DarkAsphalt)
                .border(1.dp, F1CardBorderDark, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            RollingDigitsText(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 24.sp
                ),
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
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
 * Pirelli Tyre Compound Allocation Card.
 */
@Composable
private fun PirelliTyreAllocationCard(
    tyreCompounds: List<String>,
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
                Text(
                    text = "ASIGNACIÓN OFICIAL PIRELLI",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "P Zero",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = F1GoldAccent
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Hard, Medium, Soft allocation
                val colors = listOf(
                    Color(0xFFE5E7EB) to "H",
                    Color(0xFFFACC15) to "M",
                    Color(0xFFEF4444) to "S"
                )

                tyreCompounds.forEachIndexed { index, name ->
                    val (color, letter) = colors.getOrElse(index) { Color.White to "?" }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(F1DarkAsphalt)
                            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF15151E))
                                .border(1.5.dp, color, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
                                ),
                                color = color
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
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
    val localTimeStr = remember(session.startTime) {
        session.startTime?.let { instant ->
            val zdt = instant.atZone(ZoneId.systemDefault())
            val dayName = zdt.format(DateTimeFormatter.ofPattern("EEEE", Locale("es", "ES")))
                .replaceFirstChar { it.uppercase() }
            val time = zdt.format(DateTimeFormatter.ofPattern("HH:mm"))
            "$dayName $time"
        } ?: "Horario por confirmar"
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
                    text = if (isNext) "Siguiente" else "Próximamente",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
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


fun getCircuitTechnicalSpecs(circuitId: String?): CircuitTechnicalSpecs {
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
        else ->
            CircuitTechnicalSpecs("5.300 km", 16, 2, "1:20.500", "L. Norris", "2026")
    }
}
