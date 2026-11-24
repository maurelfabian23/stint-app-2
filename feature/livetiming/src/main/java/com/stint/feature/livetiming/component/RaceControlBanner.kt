package com.stint.feature.livetiming.component

import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.stint.feature.livetiming.R
import com.stint.core.designsystem.motion.MotionTokens
import com.stint.core.designsystem.theme.F1Carbon
import com.stint.core.designsystem.theme.F1DarkAsphalt
import com.stint.core.designsystem.theme.F1GreenLive
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.RaceControlEvent
import com.stint.core.model.TrackWeather

/**
 * Visual styling data for official Formula 1 flag and session statuses.
 */
data class FlagStatusStyle(
    @StringRes val titleRes: Int,
    val color: Color,
    val onColor: Color,
    val icon: ImageVector,
    val shouldAnimatePulse: Boolean
)

/**
 * Maps [LiveTimingStatus] to its localized Race Control title (string resource), colors and animation specs.
 */
fun LiveTimingStatus.toFlagStyle(): FlagStatusStyle = when (this) {
    LiveTimingStatus.GREEN -> FlagStatusStyle(
        titleRes = R.string.livetiming_flag_green,
        color = Color(0xFF16A34A),
        onColor = Color.White,
        icon = Icons.Default.Flag,
        shouldAnimatePulse = false
    )
    LiveTimingStatus.YELLOW_SECTOR -> FlagStatusStyle(
        titleRes = R.string.livetiming_flag_yellow,
        color = Color(0xFFCA8A04),
        onColor = Color.Black,
        icon = Icons.Default.Warning,
        shouldAnimatePulse = true
    )
    LiveTimingStatus.SAFETY_CAR -> FlagStatusStyle(
        titleRes = R.string.livetiming_flag_safety_car,
        color = Color(0xFFF59E0B),
        onColor = Color.Black,
        icon = Icons.Default.Warning,
        shouldAnimatePulse = true
    )
    LiveTimingStatus.VIRTUAL_SAFETY_CAR -> FlagStatusStyle(
        titleRes = R.string.livetiming_flag_vsc,
        color = Color(0xFFF59E0B),
        onColor = Color.Black,
        icon = Icons.Default.Warning,
        shouldAnimatePulse = true
    )
    LiveTimingStatus.RED -> FlagStatusStyle(
        titleRes = R.string.livetiming_flag_red,
        color = Color(0xFFEF4444),
        onColor = Color.White,
        icon = Icons.Default.Warning,
        shouldAnimatePulse = true
    )
    LiveTimingStatus.CHEQUERED -> FlagStatusStyle(
        titleRes = R.string.livetiming_flag_chequered,
        color = Color(0xFFE2E2E6),
        onColor = Color(0xFF15151E),
        icon = Icons.Default.Flag,
        shouldAnimatePulse = false
    )
}

/**
 * RaceControlBanner renders the top status strip in the Live Timing view:
 * 1. Animated Flag Badge with official status text.
 * 2. Session progress (Laps or Session countdown).
 * 3. Track and ambient weather indicators (Track temp, Air temp, Rain risk, Wind speed).
 * 4. Optional official race control notice ticker.
 */
@Composable
fun RaceControlBanner(
    status: LiveTimingStatus,
    lapOrTimeString: String,
    weather: TrackWeather?,
    modifier: Modifier = Modifier,
    recentEvent: RaceControlEvent? = null
) {
    val flagStyle = status.toFlagStyle()

    // Pulse animation for caution / warning states
    val infiniteTransition = rememberInfiniteTransition(label = "flagPulse")
    val pulseAlpha by if (flagStyle.shouldAnimatePulse) {
        infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = MotionTokens.EmphasizedDecelerate),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(1000)),
            label = "constantAlpha"
        )
    }

    val flagScale by if (flagStyle.shouldAnimatePulse) {
        infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = MotionTokens.EmphasizedDecelerate),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flagScale"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(1000)),
            label = "constantScale"
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = 1.dp,
                color = if (flagStyle.shouldAnimatePulse) flagStyle.color.copy(alpha = pulseAlpha)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                shape = RoundedCornerShape(14.dp)
            ),
        color = F1Carbon,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Row 1: Flag Status Badge & Session Progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Animated Flag / Status Badge
                Row(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = flagScale
                            scaleY = flagScale
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(flagStyle.color.copy(alpha = if (flagStyle.shouldAnimatePulse) 0.22f else 0.16f))
                        .border(
                            width = 1.dp,
                            color = flagStyle.color.copy(alpha = if (flagStyle.shouldAnimatePulse) pulseAlpha else 0.8f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(flagStyle.color)
                            .alpha(if (flagStyle.shouldAnimatePulse) pulseAlpha else 1f)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Icon(
                        imageVector = flagStyle.icon,
                        contentDescription = stringResource(flagStyle.titleRes),
                        tint = flagStyle.color,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(flagStyle.titleRes),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = flagStyle.color
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Session Progress (Lap Count / Timer)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(F1DarkAsphalt)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = lapOrTimeString.ifEmpty { stringResource(R.string.livetiming_in_progress) },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(9.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                thickness = 1.dp
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Row 2: Weather Indicators Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Track Temp
                WeatherPill(
                    icon = Icons.Default.Thermostat,
                    iconTint = Color(0xFFFF8A00),
                    label = stringResource(R.string.livetiming_weather_track),
                    value = weather?.trackTemp?.let { "%.1f°C".format(it) } ?: "—"
                )

                Spacer(modifier = Modifier.width(12.dp))

                // Air Temp
                WeatherPill(
                    icon = Icons.Default.Thermostat,
                    iconTint = Color(0xFF64C4FF),
                    label = stringResource(R.string.livetiming_weather_air),
                    value = weather?.airTemp?.let { "%.1f°C".format(it) } ?: "—"
                )

                Spacer(modifier = Modifier.width(12.dp))

                // Rain Risk / Humidity
                val isRaining = weather?.rainfall ?: false
                WeatherPill(
                    icon = Icons.Default.WaterDrop,
                    iconTint = if (isRaining) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                    label = stringResource(if (isRaining) R.string.livetiming_weather_rain else R.string.livetiming_weather_humidity),
                    value = if (isRaining) stringResource(R.string.livetiming_weather_rain_active) else weather?.humidity?.let { "${it.toInt()}%" } ?: "—"
                )

                Spacer(modifier = Modifier.width(12.dp))

                // Wind Speed
                WeatherPill(
                    icon = Icons.Default.Air,
                    iconTint = Color(0xFFA78BFA),
                    label = stringResource(R.string.livetiming_weather_wind),
                    value = weather?.windSpeed?.let { "%.1f km/h".format(it) } ?: "—"
                )
            }

            // Optional Row 3: Official Race Control Notice
            if (recentEvent != null && recentEvent.message.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(F1DarkAsphalt)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.livetiming_race_control_notice, recentEvent.message.uppercase()),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherPill(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(14.dp),
            tint = iconTint
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
